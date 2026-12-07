package com.senyux.tools;

import java.nio.file.Path;

class ConversionResult {
	// 1. 输入文件信息（必需）
	private final Path sourceFile;

	// 2. 输出文件信息（成功时有值）
	// private final Path outputFile;

	// 3. 操作状态（必需）
	private final Status status;

	// 4. 错误信息（失败时有值）
	private final String errorMessage;

	// 5. 可选的元数据（方便 UI 展示）
	private final long originalSize;
	private final long compressedSize;
	// private final long processingTimeMs;

	// 私有构造器，使用 Builder 模式创建
	private ConversionResult(Builder builder) {
		this.sourceFile = builder.sourceFile;
		// this.outputFile = builder.outputFile;
		this.status = builder.status;
		this.errorMessage = builder.errorMessage;
		this.originalSize = builder.originalSize;
		this.compressedSize = builder.compressedSize;
		// this.processingTimeMs = builder.processingTimeMs;
	}

	// 枚举定义状态
	enum Status {
		SUCCESS, FAILURE, SKIPPED // 例如：文件已存在，跳过转换
	}

	// Getter 方法...
	// 方便 UI 获取展示信息的方法
	String getDisplayName() {
		return sourceFile.getFileName().toString();
	}

	Path getSourceFile() {
		return sourceFile;
	}

	Status getStatus() {
		return status;
	}

	String getErrorMessage() {
		return errorMessage;
	}

	String getStatusMessage() {
		if (status == Status.SUCCESS) {
			return String.format("成功: %s (%.2f KB → %.2f KB)", getDisplayName(), originalSize / 1024.0,
					compressedSize / 1024.0);
		} else {
			return String.format("失败: %s - %s", getDisplayName(), errorMessage);
		}
	}

	// Builder 模式（方便构造）
	static class Builder {
		private final Path sourceFile;
		private final Status status;
		// private Path outputFile;
		private String errorMessage;
		private long originalSize;
		private long compressedSize;
		// private long processingTimeMs;

		Builder(Path sourceFile, Status status) {
			this.sourceFile = sourceFile;
			this.status = status;
		}

		Builder outputFile(Path outputFile) {
			// this.outputFile = outputFile;
			return this;
		}

		Builder errorMessage(String errorMessage) {
			this.errorMessage = errorMessage;
			return this;
		}

		Builder originalSize(long originalSize) {
			this.originalSize = originalSize;
			return this;
		}

		Builder compressedSize(long compressedSize) {
			this.compressedSize = compressedSize;
			return this;
		}

		Builder processingTimeMs(long processingTimeMs) {
			// this.processingTimeMs = processingTimeMs;
			return this;
		}

		ConversionResult build() {
			return new ConversionResult(this);
		}
	}
}
