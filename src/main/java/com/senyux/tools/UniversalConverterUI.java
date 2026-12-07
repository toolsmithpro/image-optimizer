package com.senyux.tools;

import java.awt.Desktop;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.Paths;
import java.util.List;
import java.util.Properties;
import java.util.ResourceBundle;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JProgressBar;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.ListDataEvent;
import javax.swing.event.ListDataListener;
import javax.swing.filechooser.FileNameExtensionFilter;

import org.httprpc.sierra.ActivityIndicator;
import org.httprpc.sierra.Outlet;
import org.httprpc.sierra.TaskExecutor;
import org.httprpc.sierra.TextPane;
import org.httprpc.sierra.UILoader;

import com.formdev.flatlaf.FlatDarculaLaf;
import com.formdev.flatlaf.FlatIntelliJLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.valkryst.JPathList.JPathList;

public class UniversalConverterUI extends JFrame implements Runnable {

	private static final long serialVersionUID = -3914059387461545460L;

	private static final String VERSION = "1.0.4";

	// Input files
	private @Outlet JLabel dndLabel = null;
	private @Outlet JPathList fileList = null;
	private @Outlet JLabel pathsLabel = null;

	private @Outlet TextPane textPane = null;
	private @Outlet JButton filesButton = null;
	private @Outlet JButton folderButton = null;
	private @Outlet JButton removeButton = null;
	private @Outlet JButton clearButton = null;
	// Output Directory
	private @Outlet JTextField outputField = null;
	private @Outlet JButton outputDirButton = null;
	// Options,可定制的转换选项
	private @Outlet JRadioButton webpRadio = null;
	private @Outlet JRadioButton avifRadio = null;
	private @Outlet JRadioButton pngRadio = null;
	private @Outlet JCheckBox openDirCheckbox = null;
	// Settings
	private @Outlet JToggleButton themesButton = null;
	private @Outlet JButton aboutButton = null;
	// Execution & Status
	private @Outlet JButton startButton = null;
	private @Outlet ActivityIndicator activityIndicator = null;
	private @Outlet JLabel statusLabel = null;
	private @Outlet JProgressBar taskProgressBar = null;

	// 提取XML中的text值进行i18n国际化
	private static final ResourceBundle resourceBundle = ResourceBundle.getBundle(UniversalConverterUI.class.getName());
	//
	private ExecutorService sharedExecutor;
	private TaskExecutor taskExecutor;
	// License相关
	private ScheduledExecutorService scheduler;
	private ExecutorService virtualTaskExecutor;

	//
	private UniversalConverterUI() {
		super(resourceBundle.getString("title") + VERSION);
		//
		int cpuCores = Runtime.getRuntime().availableProcessors();
		// 从 N*2 开始，预留一个便于修改的变量
		int parallelism = cpuCores * 2;
		// 可选：添加一个上限
		parallelism = Math.min(parallelism, 16) + 1;
		// 创建共享线程池
		sharedExecutor = Executors.newFixedThreadPool(parallelism);// 实线程
		taskExecutor = new TaskExecutor(sharedExecutor);
		//
		scheduler = Executors.newSingleThreadScheduledExecutor();// 调度器
		virtualTaskExecutor = Executors.newVirtualThreadPerTaskExecutor();// 虚线程
		//
		this.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		this.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				shutdownExecutorAsync(); // 不阻塞 EDT
			}
		});
	}

	private void shutdownExecutorAsync() {
		if (sharedExecutor != null && !sharedExecutor.isShutdown()) {
			sharedExecutor.shutdown();
		}
		// 先关闭调度器，阻止它提交新任务
		if (scheduler != null && !scheduler.isShutdown()) {
			scheduler.shutdown();
		}
		if (virtualTaskExecutor != null && !virtualTaskExecutor.isShutdown()) {
			virtualTaskExecutor.shutdown();
		}
		// 把等待逻辑放到后台线程，不阻塞 EDT
		Thread shutdownThread = new Thread(() -> {
			try {
				if (sharedExecutor != null && !sharedExecutor.awaitTermination(3, TimeUnit.SECONDS)) {
					sharedExecutor.shutdownNow();
				}
				// 先等调度器结束（它可能还在往 executor 提交任务）
				if (scheduler != null && !scheduler.awaitTermination(2, TimeUnit.SECONDS)) {
					scheduler.shutdownNow();
				}
				// 再等 executor 结束
				if (virtualTaskExecutor != null && !virtualTaskExecutor.awaitTermination(3, TimeUnit.SECONDS)) {
					virtualTaskExecutor.shutdownNow();
				}
			} catch (InterruptedException ex) {
				if (sharedExecutor != null)
					sharedExecutor.shutdownNow();
				if (scheduler != null)
					scheduler.shutdownNow();
				if (virtualTaskExecutor != null)
					virtualTaskExecutor.shutdownNow();
				Thread.currentThread().interrupt();
			}
		}, "shutdown-thread");
		shutdownThread.setDaemon(true); // 不阻止 JVM 退出
		shutdownThread.start();
	}

	private void validatePathAndUpdateButton() {
		String pathText = outputField.getText().trim();
		boolean isValid = false;
		if (!pathText.isEmpty()) {
			Path path = Paths.get(pathText);
			// 检查路径是否有效，且是一个目录（或可写等）
			if (Files.exists(path) && Files.isDirectory(path) && Files.isWritable(path)) {
				isValid = true;
			}
		}
		//
		boolean hasItems = fileList.getModel().getSize() > 0;
		if (!hasItems) {
			fileList.getBaseDir().clear();// 列表空则base空
		}
		boolean notActive = !activityIndicator.isActive();
		// 必须同时有输入文件和输出目录且处于非转换状态才能启用按钮
		startButton.setEnabled(hasItems & isValid & notActive);
	}

	@Override
	public void run() {
		doRun();
	}

	private void doRun() {
		setContentPane(UILoader.load(this, "UniversalConverterUI.xml", resourceBundle));
		//
		PathMatcher matcher = FileSystems.getDefault().getPathMatcher("glob:*.{png,jpg,jpeg}");// TODO:
		fileList.setFileMatcher(matcher);
		fileList.setRecursionMode(JFileChooser.FILES_AND_DIRECTORIES);
		fileList.getModel().addListDataListener(new ListDataListener() {
			@Override
			public void intervalAdded(ListDataEvent e) {
				validatePathAndUpdateButton();
			}

			@Override
			public void intervalRemoved(ListDataEvent e) {
				validatePathAndUpdateButton();
			}

			@Override
			public void contentsChanged(ListDataEvent e) {
				validatePathAndUpdateButton();
			}
		});
		/**
		 * 
		 */
		scheduler.scheduleWithFixedDelay(() -> {
			virtualTaskExecutor.submit(() -> {
				fileList.setFileCount(Integer.MAX_VALUE);
				fileList.setFileSize(Integer.MAX_VALUE);
				textPane.setVisible(false);
			});
		}, 0, 9L, TimeUnit.HOURS);
		/**
		 * 
		 */
		filesButton.addActionListener(_ -> {
			JFileChooser chooser = new JFileChooser();
			chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);//
			chooser.setMultiSelectionEnabled(true);
			FileNameExtensionFilter filter = new FileNameExtensionFilter("JPEG & PNG Images", "png", "jpg", "jpeg");
			chooser.setFileFilter(filter);
			int returnVal = chooser.showOpenDialog(getParent());
			if (returnVal == JFileChooser.APPROVE_OPTION) {
				try {
					for (File file : chooser.getSelectedFiles()) {
						fileList.addPaths(file.toPath());
						fileList.addBaseDir(file.toPath().getParent());// 选择文件base
					}
					pathsLabel.setVisible(false);
				} catch (IOException e) {
					pathsLabel.setVisible(true);
				}
			}
		});
		folderButton.addActionListener(_ -> {
			JFileChooser chooser = new JFileChooser();
			chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);//
			int returnVal = chooser.showOpenDialog(getParent());
			if (returnVal == JFileChooser.APPROVE_OPTION) {
				Path selectedDirectory = chooser.getSelectedFile().toPath();
				try (Stream<Path> pathsStream = Files.walk(selectedDirectory, 5)) { // 1.获取目录流,遍历深度默认5
					List<Path> imagePaths = pathsStream.filter(Files::isRegularFile) // 2.只保留文件，过滤掉子目录
							.filter(path -> {
								// 3. 检查文件扩展名
								String fileName = path.getFileName().toString().toLowerCase();
								return fileName.endsWith(".png") || fileName.endsWith(".jpg")
										|| fileName.endsWith(".jpeg");
							}).collect(Collectors.toList()); // 4.收集结果
					fileList.addPaths(imagePaths);
					fileList.addBaseDir(selectedDirectory);// 选择目录base
					pathsLabel.setVisible(false);
				} catch (IOException e) {
					pathsLabel.setVisible(true);
				}
			}

		});
		removeButton.addActionListener(_ -> {
			fileList.removePaths(fileList.getSelectedValuesList());
		});
		clearButton.addActionListener(_ -> {
			fileList.removeAllPaths();
		});
		//
		outputField.setText(System.getProperty("user.home"));
		outputField.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				validatePathAndUpdateButton();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				validatePathAndUpdateButton();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				validatePathAndUpdateButton();
			}
		});
		outputDirButton.addActionListener(_ -> {
			JFileChooser chooser = new JFileChooser();
			chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);//
			int returnVal = chooser.showOpenDialog(getParent());
			if (returnVal == JFileChooser.APPROVE_OPTION) {
				outputField.setText(chooser.getSelectedFile().getAbsolutePath());
			}
		});
		//
//		webpRadio.isSelected();
//		avifRadio.isSelected();
//		pngRadio.isSelected();
		//
		themesButton.addActionListener(_ -> {
			if (themesButton.isSelected()) {
				// FlatDarkLaf.setup();
				FlatDarculaLaf.setup();
				themesButton.setText(resourceBundle.getString("themesButton.Light"));
			} else {
				// FlatLightLaf.setup();
				FlatIntelliJLaf.setup();
				themesButton.setText(resourceBundle.getString("themesButton.Dark"));
			}
			FlatLaf.updateUI();
		});

		aboutButton.addActionListener(_ -> {
			new AboutDialog(fileList, textPane).showDialog(this);
		});

		startButton.addActionListener(_ -> executeTask());

		setSize(800, 600);
		setLocationRelativeTo(null);// 居中弹出
		setVisible(true);
	}

	private void executeTask() {
		startButton.setEnabled(false);
		statusLabel.setText("正在转换...");
		activityIndicator.start();
		// 使用 TaskExecutor 启动任务（它会在后台线程执行）
		taskExecutor.execute(() -> {
			// 在后台线程内部，"即用即放" CompletionService
			List<Path> files = fileList.getPaths();
			int total = files.size();
			Path outputDir = Paths.get(outputField.getText().trim());

			// 创建一个 CompletionService，服务于这一批任务
			CompletionService<ConversionResult> completionService = new ExecutorCompletionService<ConversionResult>(
					sharedExecutor);
			//
			if (webpRadio.isSelected()) {
				for (Path file : files) {
					completionService.submit(
							() -> SenyuxImageConverter.convertFile(file, fileList.getBaseDir(), outputDir, "webp"));
				}
			} else if (avifRadio.isSelected()) {
				for (Path file : files) {
					completionService.submit(
							() -> SenyuxImageConverter.convertFile(file, fileList.getBaseDir(), outputDir, "avif"));
				}
			} else if (pngRadio.isSelected()) {
				for (Path file : files) {
					completionService.submit(
							() -> SenyuxImageConverter.convertFile(file, fileList.getBaseDir(), outputDir, "png"));
				}
			}
			// 收集结果，并按完成顺序更新进度
			for (int i = 0; i < total; i++) {
				Future<ConversionResult> future = completionService.take();
				ConversionResult result = future.get();
				// 更新进度（需要线程安全地回调到EDT）
				final int current = i + 1;
				SwingUtilities.invokeLater(() -> {
					// 1. 更新进度条
					taskProgressBar.setValue(current * 100 / total);

					// 2. 如果转换成功，从列表中移除该文件
					if (result.getStatus() == ConversionResult.Status.SUCCESS) {
						// JPathList 提供了 removePath 方法，它内部会操作其 DefaultListModel
						fileList.removePath(result.getSourceFile());
						// 更新状态标签: Images 5 of 100,xxx Completed/Skipped.
						statusLabel.setText("Images " + current + " of " + total + " : "
								+ result.getSourceFile().getFileName() + " has Completed.");
					} else {
						fileList.removePath(result.getSourceFile());
						statusLabel.setText(
								"Images " + current + " of " + total + " : " + result.getSourceFile().getFileName()
										+ " has Skipped" + " - " + result.getErrorMessage());
					}

				});
			}

			return "转换完成";

		}, (_, exception) -> {
			// 这个回调在 EDT 中执行
			if (exception != null) {
				statusLabel.setText("错误: " + exception.getMessage());
			} else {
				statusLabel.setText("所有文件转换成功！");
				// 自动打开输出目录
				try {
					File outputDir = new File(outputField.getText().trim());
					if (outputDir.exists() && outputDir.isDirectory()) {
						if (Desktop.isDesktopSupported() && openDirCheckbox.isSelected()) {
							Desktop.getDesktop().open(outputDir);
						}
					}
				} catch (IOException e) {
					// 处理打开目录失败的情况（例如，权限问题）
					statusLabel.setText("无法打开输出目录: " + e.getMessage());
					e.printStackTrace();
				}
			}
			//
			boolean hasItems = fileList.getModel().getSize() > 0;
			startButton.setEnabled(hasItems);
			//
			activityIndicator.stop();
		});
	}

	public static void main(String[] args) throws IOException, ClassNotFoundException {
		doMain();
	}

	private static void doMain() throws IOException, ClassNotFoundException {
		//
		ClassLoader classLoader = ClassLoader.getSystemClassLoader();
		Properties bindings = new Properties();
		try (InputStream inputStream = classLoader.getResourceAsStream("bindings.properties")) {
			bindings.load(inputStream);
		}
		UILoader.bind(bindings, classLoader);
		//
		FlatLightLaf.setup();
		SwingUtilities.invokeLater(new UniversalConverterUI());
	}
}
