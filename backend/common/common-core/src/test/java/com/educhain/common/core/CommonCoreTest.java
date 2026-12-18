package com.educhain.common.core;

import com.educhain.common.core.context.CorrelationIdHolder;
import com.educhain.common.core.context.TenantContext;
import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.core.dto.PageMeta;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.core.web.CorrelationIdFilter;
import com.educhain.common.core.web.GlobalExceptionHandler;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class CommonCoreTest {

    @AfterEach
    void cleanup() {
        CorrelationIdHolder.clear();
        TenantContext.clear();
    }

    @Test
    void apiResponsePopulatesCorrelationIdAndMeta() {
        CorrelationIdHolder.set("corr-123");
        PageMeta meta = new PageMeta(0, 20, 45, 3);
        ApiResponse<List<String>> resp = ApiResponse.paged(List.of("Java", "React"), meta);

        assertThat(resp.success()).isTrue();
        assertThat(resp.data()).containsExactly("Java", "React");
        assertThat(resp.meta()).isEqualTo(meta);
        assertThat(resp.error()).isNull();
        assertThat(resp.correlationId()).isEqualTo("corr-123");
        assertThat(resp.timestamp()).isNotNull();
    }

    @Test
    void tenantContextDefaultsToOneAndResetsOnClear() {
        assertThat(TenantContext.getTenantId()).isEqualTo(1L);
        TenantContext.setTenantId(42L);
        assertThat(TenantContext.getTenantId()).isEqualTo(42L);
        TenantContext.clear();
        assertThat(TenantContext.getTenantId()).isEqualTo(1L);
    }

    @Test
    void correlationFilterGeneratesAndClearsHeader() throws Exception {
        CorrelationIdFilter filter = new CorrelationIdFilter();
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertThat(response.getHeader(CorrelationIdHolder.HEADER_NAME)).isNotBlank();
        assertThat(CorrelationIdHolder.get()).isNull();
    }

    @Test
    void globalExceptionHandlerMapsBusinessException() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        ResponseEntity<ApiResponse<Void>> response = handler.handleBusiness(
                BusinessException.wrongPortal("Student accounts cannot access Mentor Portal")
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().error().code()).isEqualTo(ErrorCode.WRONG_PORTAL.name());
    }
}
