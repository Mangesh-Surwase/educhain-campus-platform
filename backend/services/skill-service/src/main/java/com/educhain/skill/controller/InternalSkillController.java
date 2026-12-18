package com.educhain.skill.controller;

import com.educhain.skill.dto.SkillOfferDto;
import com.educhain.skill.dto.SkillOfferInternalDto;
import com.educhain.skill.service.SkillOfferService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Internal service-to-service endpoints protected by {@code InternalAuthFilter}.
 */
@RestController
@RequestMapping("/internal/skills")
@RequiredArgsConstructor
public class InternalSkillController {

    private final SkillOfferService offerService;

    @GetMapping("/offers/{id}")
    public SkillOfferInternalDto getInternalOffer(@PathVariable Long id) {
        return offerService.getInternalOffer(id);
    }

    @GetMapping("/users/{userId}/verified")
    public List<SkillOfferDto> listVerifiedOffers(@PathVariable Long userId) {
        return offerService.listVerifiedOffersForUser(userId);
    }
}
