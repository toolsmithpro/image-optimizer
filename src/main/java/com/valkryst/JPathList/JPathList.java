package com.valkryst.JPathList;

import java.awt.datatransfer.DataFlavor;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetDragEvent;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.dnd.DropTargetEvent;
import java.awt.dnd.DropTargetListener;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import javax.swing.DefaultListModel;
import javax.swing.JFileChooser;
import javax.swing.JList;

/**
 * <p>
 * Represents a list of {@link Path} objects.
 * </p>
 *
 * <p>
 * Supports drag-and-drop of files and directories, as well as the ability to
 * recurse directories and add their files to the list. By default, both of
 * these features are enabled.
 * </p>
 *
 * <p>
 * Duplicate paths are not allowed.
 * </p>
 */
public class JPathList extends JList<Path> implements DropTargetListener {

	private static final long serialVersionUID = -7143644393231691204L;

	private final Logger logger = Logger.getLogger(this.getClass().getName());

	/** The list of paths. */
	private final DefaultListModel<Path> pathsListModel = new DefaultListModel<>();

	/** 记录base下的文件 */
	private final Set<Path> baseDir = new HashSet<>();

	/** Whether drag-and-drop is enabled. */
	private final AtomicBoolean dragAndDropEnabled = new AtomicBoolean(true);

	/** How to recurse directories, when using drag-and-drop. */
	private final AtomicInteger recursionMode = new AtomicInteger(-1);

	private final AtomicInteger fileCount = new AtomicInteger(20);

	private final AtomicInteger fileSize = new AtomicInteger(5 * 1024 * 1024);

	/** TODO:递归目录时用于文件的可选匹配器。 */
	private PathMatcher fileMatcher = FileSystems.getDefault().getPathMatcher("glob:*.{png,jpg,jpeg}");

	public JPathList() {
		super.setModel(pathsListModel);
		this.setDropTarget(new DropTarget(this, this));
	}

	public Set<Path> getBaseDir() {
		return baseDir;
	}

	public void addBaseDir(Path path) {
		this.baseDir.add(path);
	}

	/**
	 * Sets a PathMatcher to apply when recursing directories. Only regular files
	 * that match the matcher will be added.
	 * 
	 * @param matcher The matcher to apply, or null to disable filtering.
	 */
	public void setFileMatcher(PathMatcher matcher) {
		this.fileMatcher = matcher;
	}

	/**
	 * Gets the current file matcher.
	 * 
	 * @return The current matcher, or null if none is set.
	 */
	PathMatcher getFileMatcher() {
		return fileMatcher;
	}

	@Override
	public void dropActionChanged(final DropTargetDragEvent event) {
		// JavaDoc is unclear on what this method is supposed to do.
		// Leaving it blank for now.
	}

	@Override
	@SuppressWarnings("unchecked")
	public void drop(final DropTargetDropEvent event) {
		event.acceptDrop(DnDConstants.ACTION_COPY);

		final var transferable = event.getTransferable();
		List<File> files;

		try {
			files = (List<File>) transferable.getTransferData(DataFlavor.javaFileListFlavor);
		} catch (final Exception e) {
			logger.log(Level.SEVERE, "Failed to retrieve dropped files.", e);
			return;
		}

		for (final var file : files) {
			try {
				Path path = file.toPath();
				this.addPath(path);
				if (Files.isDirectory(path)) {
					this.addBaseDir(path);
				} else if (Files.isRegularFile(path)) {
					this.addBaseDir(path.getParent());
				}
			} catch (final IOException e) {
				logger.log(Level.WARNING, "Failed to add the path '%s' to the list.".formatted(file), e);
			}
		}
	}

	@Override
	public void dragEnter(final DropTargetDragEvent event) {
	}

	@Override
	public void dragExit(final DropTargetEvent event) {
	}

	@Override
	public void dragOver(final DropTargetDragEvent event) {
	}

	/**
	 * Adds a path to the list.
	 *
	 * @param path Path to be added.
	 *
	 * @throws FileNotFoundException If the path does not exist.
	 * @throws IllegalAccessError    If the path is not readable.
	 * @throws IllegalStateException If the path is neither a directory nor a
	 *                               regular file.
	 * @throws IOException           If an I/O error occurs when recursing
	 *                               directories.
	 * @throws NullPointerException  If {@code path} is null.
	 */
	void addPath(final Path path) throws IOException {
		Objects.requireNonNull(path);

		synchronized (pathsListModel) {
			if (pathsListModel.contains(path)) {
				return;
			}
		}

		if (Files.notExists(path)) {
			throw new FileNotFoundException("The file '%s' does not exist".formatted(path));
		}

		if (!Files.isReadable(path)) {
			throw new IllegalAccessError("The file '%s' cannot be read".formatted(path));
		}

		final var recursionMode = this.recursionMode.get();
		if (Files.isRegularFile(path)) {
			if (recursionMode == JFileChooser.DIRECTORIES_ONLY) {
				return;
			}

			synchronized (pathsListModel) {
				// FILES_ONLY
				if (pathsListModel.getSize() > fileCount.get())
					throw new IOException("The number of files has reached the limit");

				if (path.toFile().length() > fileSize.get())
					throw new IOException("The file '%s' size has reached the limit".formatted(path));

				pathsListModel.addElement(path);
			}
			return;
		}

		if (!Files.isDirectory(path)) {
			throw new IllegalStateException("The file '%s' is neither a regular file nor a directory.".formatted(path));
		}

		if (recursionMode < JFileChooser.FILES_ONLY || recursionMode > JFileChooser.FILES_AND_DIRECTORIES) {
			synchronized (pathsListModel) {
				pathsListModel.addElement(path);
			}
			return;
		}

		// final var pathsStream = Files.list(path);
		final var pathsStream = Files.walk(path, 5);// TODO:递归深度

//		final var pathsList = pathsStream.filter(p -> switch (recursionMode) {
//		case JFileChooser.FILES_ONLY -> Files.isRegularFile(p);
//		case JFileChooser.DIRECTORIES_ONLY -> Files.isDirectory(p);
//		case JFileChooser.FILES_AND_DIRECTORIES -> true;
//		default -> {
//			logger.log(Level.SEVERE, "Unknown recursion mode: " + recursionMode);
//			yield false;
//		}
//		}).toList();

		final var pathsList = pathsStream.filter(p -> {
			// 1. 首先应用原有的递归模式过滤
			boolean modeMatches = switch (recursionMode) {
			case JFileChooser.FILES_ONLY -> Files.isRegularFile(p);
			case JFileChooser.DIRECTORIES_ONLY -> Files.isDirectory(p);// 只保留文件，过滤掉子目录
			case JFileChooser.FILES_AND_DIRECTORIES -> true;
			default -> {
				logger.log(Level.SEVERE, "Unknown recursion mode: " + recursionMode);
				yield false;
			}
			};
			if (!modeMatches) {
				return false;
			}
			// 2. 如果设置了 matcher，并且当前项是一个常规文件，则应用 matcher
			if (fileMatcher != null && Files.isRegularFile(p)) {
				return fileMatcher.matches(p.getFileName()); // 注意：只匹配文件名，而非全路径
			}
			return true;
		}).toList();
		//
		pathsStream.close();

		// TODO:In these cases, we want to add the directory itself to the list.
		// 用于文件队列的时候，pathsListModel中只能是文件
//		if (recursionMode == JFileChooser.DIRECTORIES_ONLY || recursionMode == JFileChooser.FILES_AND_DIRECTORIES) {
//			synchronized (pathsListModel) {
//				pathsListModel.addElement(path);
//			}
//		}

		List<Path> filesOnly = pathsList.stream()//
				.filter(Files::isRegularFile) // 只保留普通文件，过滤掉目录和其他非文件项
				.collect(Collectors.toList());
		this.addPaths(filesOnly);// 递归调用
	}

	/**
	 * Adds one or more paths to the list.
	 *
	 * @param paths Paths to be added.
	 *
	 * @throws IOException          If an I/O error occurs.
	 * @throws NullPointerException If {@code paths} is {@code null}.
	 */
	public void addPaths(final Path... paths) throws IOException {
		Objects.requireNonNull(paths);

		for (final var path : paths) {
			this.addPath(path);
		}
	}

	/**
	 * Adds one or more paths to the list.
	 *
	 * @param paths Paths to be added.
	 *
	 * @throws IOException          If an I/O error occurs.
	 * @throws NullPointerException If {@code paths} is {@code null}.
	 */
	public void addPaths(final List<Path> paths) throws IOException {
		Objects.requireNonNull(paths);

		for (final var path : paths) {
			this.addPath(path);
		}
	}

	/** Removes all paths from the list. */
	public void removeAllPaths() {
		synchronized (pathsListModel) {
			pathsListModel.clear();
			baseDir.clear();
		}
	}

	/**
	 * Removes a path from the list.
	 *
	 * @param path Path to be removed.
	 * @throws NullPointerException If {@code path} is null.
	 */
	public void removePath(final Path path) {
		Objects.requireNonNull(path);

		synchronized (pathsListModel) {
			pathsListModel.removeElement(path);
		}
	}

	/**
	 * Removes one or more paths from the list.
	 *
	 * @param paths Paths to be removed.
	 * @throws NullPointerException If {@code paths} is {@code null}.
	 */
	void removePaths(final Path... paths) {
		Objects.requireNonNull(paths);

		for (final var path : paths) {
			this.removePath(path);
		}
	}

	/**
	 * Removes one or more paths from the list.
	 *
	 * @param paths Paths to be removed.
	 * @throws NullPointerException If {@code paths} is {@code null}.
	 */
	public void removePaths(final List<Path> paths) {
		Objects.requireNonNull(paths);

		for (final var path : paths) {
			this.removePath(path);
		}
	}

	/**
	 * <p>
	 * Retrieves a copy of the list of paths.
	 * </p>
	 *
	 * <p>
	 * The list itself is a copy, but the paths are not.
	 * </p>
	 *
	 * @return The list of paths.
	 */
	public List<Path> getPaths() {
		List<Path> list;
		synchronized (pathsListModel) {
			list = Collections.list(pathsListModel.elements());
		}

		return list;
	}

	/**
	 * Retrieves whether drag-and-drop is enabled.
	 *
	 * @return Whether drag-and-drop is enabled.
	 */
	boolean isDragAndDropEnabled() {
		return dragAndDropEnabled.get();
	}

	/**
	 * Retrieves the recursion mode.
	 *
	 * @return The recursion mode.
	 */
	int getRecursionMode() {
		return recursionMode.get();
	}

	/**
	 * Sets whether drag-and-drop is enabled.
	 *
	 * @param isEnabled Whether the feature is enabled.
	 */
	void setDragAndDropEnabled(final boolean isEnabled) {
		dragAndDropEnabled.set(isEnabled);
	}

	@Override
	public void setEnabled(boolean enabled) {
		super.setEnabled(enabled);

		if (enabled && isDragAndDropEnabled()) {
			this.setDropTarget(new DropTarget(this, this));
		} else {
			this.setDropTarget(null);
		}
	}

	/**
	 * <p>
	 * Sets how to recurse directories, when using drag-and-drop.
	 * </p>
	 *
	 * <p>
	 * Any value outside of the following are considered "NONE":
	 * </p>
	 *
	 * <ul>
	 * <li>{@link JFileChooser#FILES_ONLY}</li>
	 * <li>{@link JFileChooser#DIRECTORIES_ONLY}</li>
	 * <li>{@link JFileChooser#FILES_AND_DIRECTORIES}</li> </ul
	 *
	 * @param mode The new mode.
	 */
	public void setRecursionMode(final int mode) {
		final int[] allowedModes = { JFileChooser.FILES_ONLY, JFileChooser.DIRECTORIES_ONLY,
				JFileChooser.FILES_AND_DIRECTORIES };

		for (final var allowedMode : allowedModes) {
			if (mode == allowedMode) {
				this.recursionMode.set(mode);
				return;
			}
		}

		recursionMode.set(-1);
	}

	public void setFileCount(final int count) {
		fileCount.set(count);
	}

	public void setFileSize(final int size) {
		fileSize.set(size);
	}
}
