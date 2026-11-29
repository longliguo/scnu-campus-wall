package edu.scnu.campuswall.trigger.http;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.api.dto.ErrorResponseDTO;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class GlobalHttpExceptionHandler {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(GlobalHttpExceptionHandler.class);

    @ExceptionHandler({org.springframework.web.bind.ServletRequestBindingException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
            org.springframework.http.converter.HttpMessageNotReadableException.class,
            org.springframework.web.bind.MethodArgumentNotValidException.class})
    public ResponseEntity<ErrorResponseDTO> invalidRequest() {
        return ResponseEntity.badRequest().body(new ErrorResponseDTO("请求参数格式不正确"));
    }

    @ExceptionHandler({org.springframework.web.HttpRequestMethodNotSupportedException.class,
            org.springframework.web.HttpMediaTypeNotSupportedException.class,
            org.springframework.web.servlet.NoHandlerFoundException.class,
            org.springframework.web.servlet.resource.NoResourceFoundException.class})
    public ResponseEntity<ErrorResponseDTO> protocolError(org.springframework.web.ErrorResponse error) {
        return ResponseEntity.status(error.getStatusCode()).headers(error.getHeaders()).body(new ErrorResponseDTO("请求路径、方法或内容类型不正确"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponseDTO> unexpected(Exception error) {
        if (error instanceof org.springframework.web.ErrorResponse protocol) {
            return ResponseEntity.status(protocol.getStatusCode()).headers(protocol.getHeaders()).build();
        }
        logFailure(error, "exception", java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Throwable, Boolean>()));
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new ErrorResponseDTO("系统繁忙，请稍后重试"));
    }

    /** 只记录类型和栈帧，避免异常消息中的敏感值进入日志。 */
    private void logFailure(Throwable error, String relation, java.util.Set<Throwable> visited) {
        if (!visited.add(error)) return;
        LOG.error("请求异常关系={}，类型={}，调用栈={}", relation, error.getClass().getName(),
                java.util.Arrays.toString(error.getStackTrace()));
        for (Throwable suppressed : error.getSuppressed()) {
            logFailure(suppressed, "suppressed", visited);
        }
        if (error.getCause() != null) logFailure(error.getCause(), "cause", visited);
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponseDTO> domainError(BusinessException error) {
        HttpStatus status = switch (error.kind()) {
            case INVALID -> HttpStatus.BAD_REQUEST;
            case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case MISSING -> HttpStatus.NOT_FOUND;
        };
        return ResponseEntity.status(status).body(new ErrorResponseDTO(error.getMessage()));
    }

    @ExceptionHandler(edu.scnu.campuswall.domain.post.exception.SearchUnavailableException.class)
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
