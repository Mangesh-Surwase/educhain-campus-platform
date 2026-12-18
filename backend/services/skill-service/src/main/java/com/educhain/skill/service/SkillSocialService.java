package com.educhain.skill.service;

import com.educhain.common.core.context.TenantContext;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.skill.dto.AddOfferMediaRequest;
import com.educhain.skill.dto.AddSkillProofRequest;
import com.educhain.skill.dto.CreateOfferCommentRequest;
import com.educhain.skill.dto.SkillCardDto;
import com.educhain.skill.dto.SkillCommentDto;
import com.educhain.skill.dto.SkillMediaDto;
import com.educhain.skill.dto.SkillProofDto;
import com.educhain.skill.entity.Bookmark;
import com.educhain.skill.entity.CommentStatus;
import com.educhain.skill.entity.OfferStatus;
import com.educhain.skill.entity.SkillOffer;
import com.educhain.skill.entity.SkillOfferComment;
import com.educhain.skill.entity.SkillOfferLike;
import com.educhain.skill.entity.SkillOfferMedia;
import com.educhain.skill.entity.SkillProof;
import com.educhain.skill.repository.BookmarkRepository;
import com.educhain.skill.repository.OutboxEventRepository;
import com.educhain.skill.repository.SkillOfferCommentRepository;
import com.educhain.skill.repository.SkillOfferLikeRepository;
import com.educhain.skill.repository.SkillOfferMediaRepository;
import com.educhain.skill.repository.SkillOfferRepository;
import com.educhain.skill.repository.SkillProofRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Handles MinIO skill media attachments, likes, threaded comments, bookmarks, and proof links.
 */
@Service
@RequiredArgsConstructor
public class SkillSocialService {

    private static final int MAX_MEDIA_PER_OFFER = 8;

    private final SkillOfferRepository offerRepository;
    private final SkillOfferMediaRepository mediaRepository;
    private final SkillOfferLikeRepository likeRepository;
    private final SkillOfferCommentRepository commentRepository;
    private final SkillProofRepository proofRepository;
    private final BookmarkRepository bookmarkRepository;
    private final SkillDiscoveryService discoveryService;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;

    /**
     * Attaches a {@code skill-media} file stored in MinIO to an offer owned by the caller.
     */
    @Transactional
    public SkillMediaDto addMedia(Long ownerId, Long offerId, AddOfferMediaRequest request) {
        SkillOffer offer = getOwnedOffer(ownerId, offerId);
        List<SkillOfferMedia> existing = mediaRepository.findAllByOfferIdOrderBySortOrderAscIdAsc(offer.getId());
        if (existing.size() >= MAX_MEDIA_PER_OFFER) {
            throw BusinessException.conflict("Maximum " + MAX_MEDIA_PER_OFFER + " media attachments allowed per offer");
        }
        SkillOfferMedia media = new SkillOfferMedia();
        media.setOfferId(offer.getId());
        media.setFileId(request.fileId().trim());
        media.setMediaType(request.mediaType());
        media.setCaption(request.caption() == null ? null : request.caption().trim());
        media.setSortOrder(request.sortOrder());
        return discoveryService.toMediaDto(mediaRepository.save(media));
    }

    /**
     * Removes a media attachment from an offer owned by the caller.
     */
    @Transactional
    public void deleteMedia(Long ownerId, Long offerId, Long mediaId) {
        SkillOffer offer = getOwnedOffer(ownerId, offerId);
        SkillOfferMedia media = mediaRepository.findByIdAndOfferId(mediaId, offer.getId())
                .orElseThrow(() -> BusinessException.notFound("Media attachment not found"));
        mediaRepository.delete(media);
    }

    /**
     * Records a like on an active skill offer and publishes {@code skill.offer_liked}.
     */
    @Transactional
    public int likeOffer(Long userId, Long offerId) {
        SkillOffer offer = getVisibleOffer(offerId);
        if (!likeRepository.existsByOfferIdAndUserId(offerId, userId)) {
            SkillOfferLike like = new SkillOfferLike();
            like.setOfferId(offerId);
            like.setUserId(userId);
            likeRepository.save(like);

            offer.setLikesCount(offer.getLikesCount() + 1);
            offerRepository.save(offer);

            outboxEventRepository.save(outboxEventFactory.create(
                    "SkillOffer",
                    String.valueOf(offerId),
                    EventTopics.SKILL_OFFER_LIKED,
                    "skill-service",
                    new DomainPayloads.SkillOfferLikedPayload(offerId, offer.getOwnerId(), userId)
            ));
        }
        return offer.getLikesCount();
    }

    /**
     * Removes the caller's like from a skill offer.
     */
    @Transactional
    public int unlikeOffer(Long userId, Long offerId) {
        SkillOffer offer = getVisibleOffer(offerId);
        likeRepository.findByOfferIdAndUserId(offerId, userId).ifPresent(existing -> {
            likeRepository.delete(existing);
            offer.setLikesCount(Math.max(0, offer.getLikesCount() - 1));
            offerRepository.save(offer);
        });
        return offer.getLikesCount();
    }

    /**
     * Lists visible comments for an offer in chronological order.
     */
    @Transactional(readOnly = true)
    public List<SkillCommentDto> listComments(Long offerId) {
        getVisibleOffer(offerId);
        return discoveryService.listVisibleComments(offerId);
    }

    /**
     * Posts a comment or reply on an offer and publishes {@code skill.offer_commented}.
     */
    @Transactional
    public SkillCommentDto addComment(Long authorId, Long offerId, CreateOfferCommentRequest request) {
        SkillOffer offer = getVisibleOffer(offerId);
        if (request.parentCommentId() != null) {
            SkillOfferComment parent = commentRepository.findByIdAndOfferId(request.parentCommentId(), offerId)
                    .orElseThrow(() -> BusinessException.notFound("Parent comment not found"));
            if (parent.getStatus() != CommentStatus.VISIBLE) {
                throw BusinessException.conflict("Cannot reply to a removed comment");
            }
        }

        SkillOfferComment comment = new SkillOfferComment();
        comment.setOfferId(offerId);
        comment.setAuthorId(authorId);
        comment.setParentCommentId(request.parentCommentId());
        comment.setContent(request.content().trim());
        comment.setStatus(CommentStatus.VISIBLE);
        SkillOfferComment saved = commentRepository.save(comment);

        offer.setCommentsCount(offer.getCommentsCount() + 1);
        offerRepository.save(offer);

        String preview = saved.getContent().length() > 100
                ? saved.getContent().substring(0, 97) + "..."
                : saved.getContent();
        outboxEventRepository.save(outboxEventFactory.create(
                "SkillOffer",
                String.valueOf(offerId),
                EventTopics.SKILL_OFFER_COMMENTED,
                "skill-service",
                new DomainPayloads.SkillOfferCommentedPayload(
                        offerId, saved.getId(), offer.getOwnerId(), authorId, preview)
        ));
        return discoveryService.toCommentDto(saved);
    }

    /**
     * Hides a comment if the caller is the comment author, offer owner, or an admin.
     */
    @Transactional
    public void deleteComment(Long actorId, boolean isAdmin, Long offerId, Long commentId) {
        SkillOffer offer = getVisibleOffer(offerId);
        SkillOfferComment comment = commentRepository.findByIdAndOfferId(commentId, offerId)
                .orElseThrow(() -> BusinessException.notFound("Comment not found"));
        boolean allowed = isAdmin
                || comment.getAuthorId().equals(actorId)
                || offer.getOwnerId().equals(actorId);
        if (!allowed) {
            throw BusinessException.forbidden("You do not have permission to delete this comment");
        }
        if (comment.getStatus() == CommentStatus.VISIBLE) {
            comment.setStatus(CommentStatus.HIDDEN);
            commentRepository.save(comment);
            offer.setCommentsCount(Math.max(0, offer.getCommentsCount() - 1));
            offerRepository.save(offer);
        }
    }

    /**
     * Saves an offer to the user's bookmarks idempotently.
     */
    @Transactional
    public void bookmarkOffer(Long userId, Long offerId) {
        getVisibleOffer(offerId);
        if (!bookmarkRepository.existsByUserIdAndOfferId(userId, offerId)) {
            Bookmark bookmark = new Bookmark();
            bookmark.setUserId(userId);
            bookmark.setOfferId(offerId);
            bookmarkRepository.save(bookmark);
        }
    }

    /**
     * Removes an offer from the user's bookmarks.
     */
    @Transactional
    public void removeBookmark(Long userId, Long offerId) {
        bookmarkRepository.findByUserIdAndOfferId(userId, offerId).ifPresent(bookmarkRepository::delete);
    }

    /**
     * Lists bookmarked active offers for the current user.
     */
    @Transactional(readOnly = true)
    public List<SkillCardDto> listMyBookmarks(Long userId) {
        Long tenantId = TenantContext.getTenantId();
        List<Long> offerIds = bookmarkRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(Bookmark::getOfferId)
                .toList();
        if (offerIds.isEmpty()) {
            return List.of();
        }
        Map<Long, SkillOffer> byId = offerRepository.findActiveByIds(tenantId, offerIds).stream()
                .collect(Collectors.toMap(SkillOffer::getId, Function.identity()));
        List<SkillOffer> ordered = offerIds.stream()
                .map(byId::get)
                .filter(o -> o != null)
                .toList();
        return discoveryService.hydrateCards(userId, ordered);
    }

    /**
     * Attaches a verifiable project/certificate/link proof to an offer owned by the caller.
     */
    @Transactional
    public SkillProofDto addProof(Long ownerId, Long offerId, AddSkillProofRequest request) {
        SkillOffer offer = getOwnedOffer(ownerId, offerId);
        SkillProof proof = new SkillProof();
        proof.setOfferId(offer.getId());
        proof.setType(request.type());
        proof.setUrlOrFileId(request.urlOrFileId().trim());
        proof.setDescription(request.description() == null ? null : request.description().trim());
        return discoveryService.toProofDto(proofRepository.save(proof));
    }

    /**
     * Deletes a proof attached to an offer owned by the caller.
     */
    @Transactional
    public void deleteProof(Long ownerId, Long offerId, Long proofId) {
        SkillOffer offer = getOwnedOffer(ownerId, offerId);
        SkillProof proof = proofRepository.findByIdAndOfferId(proofId, offer.getId())
                .orElseThrow(() -> BusinessException.notFound("Proof not found"));
        proofRepository.delete(proof);
    }

    private SkillOffer getOwnedOffer(Long ownerId, Long offerId) {
        Long tenantId = TenantContext.getTenantId();
        SkillOffer offer = offerRepository.findWithDetailsByIdAndTenantId(offerId, tenantId)
                .orElseThrow(() -> BusinessException.notFound("Skill offer not found"));
        if (!offer.getOwnerId().equals(ownerId)) {
            throw BusinessException.forbidden("You do not own this skill offer");
        }
        if (offer.getStatus() == OfferStatus.DELETED || offer.getStatus() == OfferStatus.HIDDEN) {
            throw new BusinessException(ErrorCode.CONFLICT, "This offer can no longer be modified");
        }
        return offer;
    }

    private SkillOffer getVisibleOffer(Long offerId) {
        Long tenantId = TenantContext.getTenantId();
        SkillOffer offer = offerRepository.findWithDetailsByIdAndTenantId(offerId, tenantId)
                .orElseThrow(() -> BusinessException.notFound("Skill offer not found"));
        if (offer.getStatus() == OfferStatus.DELETED || offer.getStatus() == OfferStatus.HIDDEN) {
            throw BusinessException.notFound("Skill offer is no longer available");
        }
        return offer;
    }
}
