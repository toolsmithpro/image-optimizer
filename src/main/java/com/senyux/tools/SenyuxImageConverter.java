package com.senyux.tools;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import com.idrsolutions.image.png.PngCompressor;
import com.senyux.tools.ConversionResult.Status;
import com.twelvemonkeys.contrib.exif.EXIFUtilities;

import imagify.ImageFormat;

class SenyuxImageConverter {

	static ConversionResult convertFile(Path sourcePath, Set<Path> baseDir, Path outputDir, String format) {
		return doConvertFile(sourcePath, baseDir, outputDir, format);
	}

	private static Path buildOutputPath(Path sourcePath, Set<Path> baseDir, Path outputDir) {
		// 1. 将Set转换为List并按路径长度降序排序（即从最长到最短）
		List<Path> sortedBases = new ArrayList<>(baseDir);
		sortedBases.sort(Comparator.comparingInt(Path::getNameCount).reversed());
		// 2. 在排序后的列表中查找匹配的基准目录
		for (Path base : sortedBases) {
			if (sourcePath.startsWith(base)) {
				Path relativePath = null;
				if (base.getParent() != null) {
					relativePath = base.getParent().relativize(sourcePath);
				} else {
					relativePath = base.relativize(sourcePath);
				}
				return outputDir.resolve(relativePath);
			}
		}
		// 3. 如果没有找到匹配，则直接放在输出根目录下
		return outputDir.resolve(sourcePath.getFileName());
	}

	private static ConversionResult doConvertFile(Path sourcePath, Set<Path> baseDir, Path outputDir, String format) {
		Path outputParent = buildOutputPath(sourcePath, baseDir, outputDir).getParent();
		try {
			Files.createDirectories(outputParent);
		} catch (IOException e) {
			e.printStackTrace();
		}
		/**
		 * 
		 */
		String sourceName = sourcePath.getFileName().toString();
		int i = sourceName.lastIndexOf(".");
		String shortName = sourceName.substring(0, i);
		String suffix = sourceName.substring(i + 1);
		//
		String outputName = shortName + "." + format;
		//
		if ((suffix.equalsIgnoreCase("jpeg") || suffix.equalsIgnoreCase("jpg")) && format.equals("png")) {
			outputName = shortName + ".null." + format;// 不支持jpg转png,会自动清理空文件
		} else if (sourcePath.startsWith(outputDir) && suffix.equalsIgnoreCase("png") && format.equals("png")) {
			outputName = shortName + ".min." + format;// 压缩时避免同目录冲掉源文件
		}
		//
		Path outputPath = outputParent.resolve(outputName);// 构建输出路径
		/**
		 * 
		 */
		try (InputStream fis = Files.newInputStream(sourcePath); OutputStream fos = Files.newOutputStream(outputPath)) {
			if (format.equals("webp")) {
				// BufferedImage image = ImageIO.read(fis);//无法自动修正方向信息
				// 用twelvemonkeys直接获取经过方向修正的BufferedImage
				BufferedImage image = (BufferedImage) EXIFUtilities.readWithOrientation(fis).getRenderedImage();
				//
				ImageFormat.WEBP.lossless(); // VP8L, pixel for pixel
				ImageFormat.WEBP.compressionMethod(2);
				//
				byte[] webp = imagify.ImageWriter.toBytes(image, ImageFormat.WEBP, 0.72);// 1~100,默认75
				fos.write(webp);
			} else if (format.equals("avif")) {
				// BufferedImage image = ImageIO.read(fis);//无法自动修正方向信息
				// 用twelvemonkeys直接获取经过方向修正的BufferedImage
				BufferedImage image = (BufferedImage) EXIFUtilities.readWithOrientation(fis).getRenderedImage();
				//
				ImageFormat.AVIF.speed(4); // 0 (slowest, best) to 10 (fastest)
				ImageFormat.AVIF.alphaQuality(90); // 0 to 100, 100 keeps every value
				ImageFormat.AVIF.subsampling(ImageFormat.Avif.Subsampling.YUV444);// 静态图像默认使用 YUV444 编码，动画则使用 YUV420 编码
				ImageFormat.AVIF.chromaDownsampling(ImageFormat.Avif.ChromaDownsampling.SHARP_YUV);
				//
				byte[] avif = imagify.ImageWriter.toBytes(image, ImageFormat.AVIF, 0.56);
				fos.write(avif);
			} else if (suffix.equalsIgnoreCase("png") && format.equals("png")) {
				PngCompressor.compress(fis, fos);// 仅PNG才可做量化压缩
			} else {
				throw new RuntimeException("Unsupported conversion: " + suffix + " --> " + format);
			}
			// 转换成功，构建结果...
			return new ConversionResult.Builder(sourcePath, Status.SUCCESS).outputFile(outputPath).build();
		} catch (Exception e) {
			deleteEmptyFile(outputPath);// 清理空文件
			return new ConversionResult.Builder(sourcePath, Status.FAILURE).errorMessage(e.getMessage()).build();
		}
	}

	private static void deleteEmptyFile(Path path) {
		if (path == null)
			return;
		try {
			if (Files.exists(path) && Files.isRegularFile(path) && Files.size(path) == 0) {
				Files.delete(path);
			}
		} catch (IOException e) {

		}
	}
}
