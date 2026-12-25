package io.github.miuxingg.jv_messenger.shared.storage;

/** File bị ghi đè hoặc bị xóa trong lúc server đang kiểm tra. */
public class FileChangedException extends RuntimeException {
    public FileChangedException(String key) {
        super("File changed or removed: " + key);
    }
}
