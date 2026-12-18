package com.educhain.admin.client;

import com.educhain.admin.dto.AdminMentorApplicationDto;

import java.util.List;

public interface MentorshipGatewayPort {
    List<AdminMentorApplicationDto> listApplications(String status);

    AdminMentorApplicationDto decideApplication(Long applicationId, Long reviewerId, boolean approved, String reviewNote);
}
