package com.senyux.tools;

import java.util.HashMap;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;

import org.httprpc.sierra.Outlet;
import org.httprpc.sierra.TextPane;
import org.httprpc.sierra.UILoader;

import com.valkryst.JPathList.JPathList;

public class AboutDialog {

	private static final String VERSION = "1.0.4";

	private @Outlet JLabel statusLabel = null;

	private @Outlet JButton cancelButton = null;

	private static final ResourceBundle resourceBundle = ResourceBundle.getBundle(AboutDialog.class.getName());
	//
	JPathList fileList = null;

	TextPane textPane = null;

	Map<String, String> map = null;

	AboutDialog(JPathList fileList, TextPane textPane) {
		this.fileList = fileList;
		this.textPane = textPane;
		this.map = new HashMap<String, String>();
	}

	void showDialog(JFrame parentFrame) {
		JDialog dialog = new JDialog(parentFrame, resourceBundle.getString("title") + VERSION, true);
		dialog.setContentPane(UILoader.load(this, "AboutDialog.xml", resourceBundle));
		dialog.pack();
		dialog.setLocationRelativeTo(parentFrame);
		//
		cancelButton.addActionListener(_ -> {
			dialog.dispose();// 关闭对话框
		});
		dialog.setVisible(true);
	}
}
