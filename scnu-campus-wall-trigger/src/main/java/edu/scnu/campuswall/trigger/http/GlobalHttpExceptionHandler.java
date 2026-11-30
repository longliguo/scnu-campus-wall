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
            if (protocol.getStatusCode().is5xxServerError()) logFailure(error);
            return ResponseEntity.status(protocol.getStatusCode()).headers(protocol.getHeaders())
                    .body(new ErrorResponseDTO(protocol.getStatusCode().is5xxServerError()
                            ? "系统繁忙，请稍后重试" : "请求无法处理，请检查请求参数"));
        }
        logFailure(error);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new ErrorResponseDTO("系统繁忙，请稍后重试"));
    }

    /** 保留标准多行堆栈；原始异常消息可能包含 SQL 参数、凭据或远端响应，不直接记录。 */
    private void logFailure(Throwable error) {
        java.util.Set<Throwable> visited = java.util.Collections.newSetFromMap(
                new java.util.IdentityHashMap<Throwable, Boolean>());
        LOG.error("请求处理失败，异常类型={}", error.getClass().getName(), diagnosticTrace(error, visited));
    }

    private Throwable diagnosticTrace(Throwable error, java.util.Set<Throwable> visited) {
        if (!visited.add(error)) return null;
        String summary = error.getClass().getName();
        if (error instanceof java.sql.SQLException sql) {
            String state = sql.getSQLState();
            if (state == null || !state.matches("[A-Z0-9]{5}")) state = "unknown";
            String reason = switch (sql.getErrorCode()) {
                case 1045 -> "数据库认证失败";
                case 1049 -> "数据库不存在";
                case 1054 -> "数据库字段不存在";
                case 1062 -> "唯一约束冲突";
                case 1146 -> "数据库表不存在";
                case 1205 -> "数据库锁等待超时";
                case 1213 -> "数据库事务死锁";
                default -> "数据库操作失败";
            };
            summary += " [SQLState=" + state + ", errorCode=" + sql.getErrorCode() + ", " + reason + "]";
        }
        Throwable trace = new Throwable(summary);
        trace.setStackTrace(error.getStackTrace());
        if (error.getCause() != null) {
            Throwable cause = diagnosticTrace(error.getCause(), visited);
            if (cause != null) trace.initCause(cause);
        }
        for (Throwable original : error.getSuppressed()) {
            Throwable suppressed = diagnosticTrace(original, visited);
            if (suppressed != null) trace.addSuppressed(suppressed);
        }
        return trace;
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
    public ResponseEntity<ErrorResponseDTO> searchUnavailable(edu.scnu.campuswall.domain.post.exception.SearchUnavailableException error) {
        logFailure(error);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ErrorResponseDTO("帖子搜索暂不可用，请稍后重试"));
    }

    @ExceptionHandler(QueryTimeoutException.class)
    public ResponseEntity<ErrorResponseDTO> queryTimeout(QueryTimeoutException error) {
        logFailure(error);
        return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).body(new ErrorResponseDTO("查询超时，请重试"));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponseDTO> uploadTooLarge() {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(new ErrorResponseDTO("图片超过 5 MB"));
    }
}
