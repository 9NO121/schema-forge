package io.schemaforge;

/**
 * SchemaForge 统一运行时异常：定义校验错误、配置错误与 DDL 执行失败（fail-fast 开启时）均抛出本异常终止启动。
 *
 * @author wuzijian
 */
public class SchemaForgeException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * 以错误信息构造异常
     *
     * @param message 错误信息（中文，指出具体表 / 列 / 索引 / bean 名）
     */
    public SchemaForgeException(String message) {
        super(message);
    }

    /**
     * 以错误信息与底层原因构造异常
     *
     * @param message 错误信息
     * @param cause   底层异常
     */
    public SchemaForgeException(String message, Throwable cause) {
        super(message, cause);
    }
}