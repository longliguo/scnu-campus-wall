package edu.scnu.campuswall.trigger.http;

import edu.scnu.campuswall.domain.community.model.CommunityException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class CommunityErrorHandler {
    public record ErrorResponseDTO(String message) {}

    @ExceptionHandler(CommunityException.class)
    public ResponseEntity<ErrorResponseDTO> domainError(CommunityException error) {
        HttpStatus status = switch (error.kind()) {
            case INVALID -> HttpStatus.BAD_REQUEST;
            case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case MISSING -> HttpStatus.NOT_FOUND;
        };
        return ResponseEntity.status(status).body(new ErrorResponseDTO(error.getMessage()));
    }

    @ExceptionHandler(edu.scnu.campuswall.types.exception.SearchUnavailableException.class)
    public ResponseEntity<ErrorResponseDTO> searchUnavailable() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ErrorResponseDTO("帖子搜索暂不可用，请稍后重试"));
    }

    @ExceptionHandler(QueryTimeoutException.class)
    public ResponseEntity<ErrorResponseDTO> queryTimeout() {
        return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).body(new ErrorResponseDTO("查询超时，请重试"));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponseDTO> uploadTooLarge() {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(new ErrorResponseDTO("图片超过 5 MB"));
    }
}
