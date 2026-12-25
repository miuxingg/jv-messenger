package io.github.miuxingg.jv_messenger.shared.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    // Common
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "COMMON_400", "Validation failed"),
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "COMMON_400_1", "Bad request"),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "COMMON_401", "Authentication required"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "COMMON_403", "Access denied"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "COMMON_404", "Resource not found"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "COMMON_405", "Method not allowed"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_500", "Internal server error"),

    // Auth
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "AUTH_001", "Invalid username or password"),
    USERNAME_TAKEN(HttpStatus.CONFLICT, "AUTH_002", "Username already exists"),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH_003", "Refresh token is invalid or expired"),

    // User
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "USER_001", "User not found"),

    // Conversation
    CONVERSATION_NOT_FOUND(HttpStatus.NOT_FOUND, "MSG_001", "Conversation not found"),
    REPLY_MESSAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "MSG_002", "Replied message not found"),
    NOT_A_GROUP(HttpStatus.BAD_REQUEST, "MSG_003", "Conversation is not a group"),
    MESSAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "MSG_004", "Message not found"),
    NOT_MESSAGE_SENDER(HttpStatus.FORBIDDEN, "MSG_005", "Only the sender can change this message"),

    // Attachment
    ATTACHMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "FILE_001", "Attachment not found"),
    ATTACHMENT_NOT_UPLOADED(HttpStatus.CONFLICT, "FILE_002", "File has not been uploaded, or was changed"),
    ATTACHMENT_INVALID(HttpStatus.BAD_REQUEST, "FILE_003", "Invalid file"),
    ATTACHMENT_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "FILE_004", "File is too large"),
    ATTACHMENT_PROCESSING(HttpStatus.CONFLICT, "FILE_005", "Attachment is being processed"),
    ATTACHMENT_NOT_USABLE(HttpStatus.CONFLICT, "FILE_006", "Attachment is not ready or already sent"),
    STORAGE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "FILE_007", "File storage is unavailable");

    private final HttpStatus status;
    private final String code;
    private final String message;

    ErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    /**
     * Dùng cho lỗi có sẵn của Spring (route không tồn tại, sai method, JSON
     * sai...).
     */
    public static ErrorCode fromStatus(int status) {
        return switch (status) {
            case 400 -> BAD_REQUEST;
            case 401 -> UNAUTHENTICATED;
            case 403 -> ACCESS_DENIED;
            case 404 -> RESOURCE_NOT_FOUND;
            case 405 -> METHOD_NOT_ALLOWED;
            default -> INTERNAL_ERROR;
        };
    }
}