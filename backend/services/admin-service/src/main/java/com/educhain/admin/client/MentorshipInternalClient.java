package com.educhain.admin.client;

import com.educhain.admin.config.AdminProperties;
import com.educhain.admin.dto.AdminMentorApplicationDto;
import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

@Component
public class MentorshipInternalClient implements MentorshipGatewayPort {

    private final RestClient restClient;
    private final InternalServiceTokenService internalServiceTokenService;

    public MentorshipInternalClient(
            RestClient.Builder builder,
            AdminProperties adminProperties,
            InternalServiceTokenService internalServiceTokenService
    ) {
        this.restClient = builder.baseUrl(adminProperties.getMentorshipServiceUrl()).build();
        this.internalServiceTokenService = internalServiceTokenService;
    }

    @Override
    public List<AdminMentorApplicationDto> listApplications(String status) {
        String uri = status != null && !status.isBlank()
                ? "/internal/mentorship/applications?status=" + status
                : "/internal/mentorship/applications";
        ApiResponse<List<AdminMentorApplicationDto>> response = restClient.get()
                .uri(uri)
                .header(InternalAuthFilter.INTERNAL_HEADER, internalServiceTokenService.issueToken("admin-service"))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        if (response == null || !response.success() || response.data() == null) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Failed to fetch mentor applications");
        }
        return response.data();
    }

    @Override
    public AdminMentorApplicationDto decideApplication(Long applicationId, Long reviewerId, boolean approved, String reviewNote) {
        record InternalDecisionPayload(Boolean approved, Long reviewerId, String reviewNote) {}
        ApiResponse<AdminMentorApplicationDto> response = restClient.post()
                .uri("/internal/mentorship/applications/{id}/decision", applicationId)
                .contentType(MediaType.APPLICATION_JSON)
                .header(InternalAuthFilter.INTERNAL_HEADER, internalServiceTokenService.issueToken("admin-service"))
                .body(new InternalDecisionPayload(approved, reviewerId, reviewNote))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        if (response == null || !response.success() || response.data() == null) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Failed to submit mentor application decision");
        }
        return response.data();
    }
}
