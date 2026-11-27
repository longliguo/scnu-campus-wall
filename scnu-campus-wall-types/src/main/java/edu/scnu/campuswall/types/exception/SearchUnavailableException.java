package edu.scnu.campuswall.types.exception;

/** 搜索服务不可用，消息不包含远端原始响应或凭据。 */
public class SearchUnavailableException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public SearchUnavailableException(String message) {
        super(message);
    }

    public SearchUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
