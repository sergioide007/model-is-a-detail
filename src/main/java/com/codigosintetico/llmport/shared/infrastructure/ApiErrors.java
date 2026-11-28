package com.codigosintetico.llmport.shared.infrastructure;

import com.codigosintetico.llmport.shared.domain.Conflict;
import com.codigosintetico.llmport.shared.application.Forbidden;
import com.codigosintetico.llmport.shared.domain.NotFound;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class ApiErrors {

    private static final Logger LOG = LoggerFactory.getLogger("security");

    @ExceptionHandler(NotFound.class)
    ProblemDetail notFound(NotFound failure) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, failure.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail invalidRequest(IllegalArgumentException failure) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, failure.getMessage());
    }

    @ExceptionHandler(Conflict.class)
    ProblemDetail conflict(Conflict failure) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, failure.getMessage());
    }

    @ExceptionHandler(Forbidden.class)
    ProblemDetail forbidden(Forbidden failure, HttpServletRequest request) {
        LOG.atWarn().setMessage("security.forbidden").addKeyValue("method", request.getMethod())
                .addKeyValue("path", request.getRequestURI()).addKeyValue("reason", failure.getMessage()).log();
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, failure.getMessage());
    }
}
