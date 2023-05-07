package recoveryTool.extractor;

import recoveryTool.component.ComponentGraphGenerator;
import recoveryTool.component.ComponentTree;
import recoveryTool.component.graph.ComponentGraph;
import recoveryTool.extractor.graph.FileGraph;
import recoveryTool.module.ModuleGraphGenerator;
import recoveryTool.module.graph.ModuleGraph;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.util.List;

public class ToolView extends JFrame {
    private JLabel label1, label2, label3, label4;
    private JTextField textField;
    private JComboBox<String> comboBox;
    private JButton buttonForSelectFile;
    private JButton buttonForConfirm;
    private JButton buttonForSelectClass;
    private JButton buttonForExit;
    private JSpinner spinner;
    private ToolView toolView = this;
    private int screenWidth = Toolkit.getDefaultToolkit().getScreenSize().width;
    private int screenHeight = Toolkit.getDefaultToolkit().getScreenSize().height;
    private String srcPath = null, classPath = null;
    private int k = -1, type = 1;

    public ToolView() {
        setTitle("输入框和下拉框");
        setSize(1000, 562);
        setLocation((screenWidth - 1000) / 2, (screenHeight - 562) / 2);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel panel = new JPanel();
        panel.setLayout(null);

//        buttonForExit = new JButton("退出");
//        buttonForExit.setBounds((int) (this.getWidth() * 0.1), (int) (this.getHeight() * 0.1), this.getWidth() / 12, this.getHeight() / 14);
//        buttonForExit.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                System.exit(0);
//            }
//        });
//        panel.add(buttonForExit);

        label1 = new JLabel("最终组件数量(可不指定):");
        label1.setBounds((int) (this.getWidth() * 0.35), (int) (this.getHeight() * 0.23), this.getWidth() / 6, this.getHeight() / 14);
        panel.add(label1);
        spinner = new JSpinner(new SpinnerNumberModel());
        spinner.setBounds((int) (this.getWidth() * 0.55), (int) (this.getHeight() * 0.23), this.getWidth() / 6, this.getHeight() / 14);
        panel.add(spinner);

        label2 = new JLabel("选择语言类型:");
        label2.setBounds((int) (this.getWidth() * 0.35), (int) (this.getHeight() * 0.33), this.getWidth() / 6, this.getHeight() / 14);
        panel.add(label2);
        String[] languages = {"java", "c++"};
        comboBox = new JComboBox<>(languages);
        comboBox.setBounds((int) (this.getWidth() * 0.55), (int) (this.getHeight() * 0.33), this.getWidth() / 6, this.getHeight() / 14);
        panel.add(comboBox);

        buttonForSelectFile = new JButton("选择源代码");
        buttonForSelectFile.setBounds((int) (this.getWidth() * 0.35), (int) (this.getHeight() * 0.43), this.getWidth() / 6, this.getHeight() / 14);
        buttonForSelectFile.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                JFileChooser chooser = new JFileChooser();
                chooser.setCurrentDirectory(new File("."));
                chooser.setDialogTitle("选择文件夹");
                chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
                chooser.setAcceptAllFileFilterUsed(false);

                if (chooser.showOpenDialog(toolView) == JFileChooser.APPROVE_OPTION) {
                    srcPath = chooser.getSelectedFile().toString();
                    label3.setText(srcPath);
                }
            }
        });
        panel.add(buttonForSelectFile);
        label3 = new JLabel("未选择文件夹");
        label3.setBounds((int) (this.getWidth() * 0.55), (int) (this.getHeight() * 0.43), this.getWidth(), this.getHeight() / 14);
        panel.add(label3);

        buttonForSelectClass = new JButton("选择java编译结果");
        buttonForSelectClass.setBounds((int) (this.getWidth() * 0.35), (int) (this.getHeight() * 0.53), this.getWidth() / 6, this.getHeight() / 14);
        buttonForSelectClass.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                JFileChooser chooser = new JFileChooser();
                chooser.setCurrentDirectory(new File("."));
                chooser.setDialogTitle("选择文件夹");
                chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
                chooser.setAcceptAllFileFilterUsed(false);

                if (chooser.showOpenDialog(toolView) == JFileChooser.APPROVE_OPTION) {
                    classPath = chooser.getSelectedFile().toString();
                    label4.setText(classPath);
                }
            }
        });
        panel.add(buttonForSelectClass);
        label4 = new JLabel("未选择文件夹");
        label4.setBounds((int) (this.getWidth() * 0.55), (int) (this.getHeight() * 0.53), this.getWidth(), this.getHeight() / 14);
        panel.add(label4);


        buttonForConfirm = new JButton("确定");
        buttonForConfirm.setBounds((int) (this.getWidth() * 0.45), (int) (this.getHeight() * 0.8), this.getWidth() / 10, this.getHeight() / 14);
        buttonForConfirm.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                k = (int) spinner.getValue();
                String selectedText = comboBox.getSelectedItem().toString();
                if (selectedText.equals("java")) {
                    type = 1;
                } else {
                    type = 2;
                }

                System.out.println(k);
                System.out.println(selectedText);
                System.out.println(srcPath);

                toolView.setVisible(false);

                FileGraphGenerator fileGraphGenerator = FileGraphGenerator.getInstance();
                ModuleGraphGenerator moduleGraphGenerator = ModuleGraphGenerator.getInstance();
                ComponentGraphGenerator componentGraphGenerator = ComponentGraphGenerator.getInstance();


                FileGraph fileGraph = fileGraphGenerator.generateFileGraph("", srcPath, classPath, type, k);
                ModuleGraph moduleGraph = moduleGraphGenerator.generateModuleGraph(fileGraph);

                List<ComponentGraph> componentGraphList = componentGraphGenerator.generateComponentGraph(moduleGraph);

                ComponentTree fileTree = new ComponentTree(toolView, componentGraphList.get(0), componentGraphList.get(1));
                fileTree.setVisible(true);
            }
        });
        panel.add(buttonForConfirm);


        add(panel);
    }
}
