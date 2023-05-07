package recoveryTool.component;

import recoveryTool.component.graph.ComponentGraph;
import recoveryTool.component.graph.ComponentNode;
import recoveryTool.extractor.graph.FileNode;
import recoveryTool.module.graph.ModuleNode;
import recoveryTool.extractor.ToolView;

import javax.swing.*;
import javax.swing.tree.DefaultMutableTreeNode;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;

public class ComponentTree extends JFrame implements ActionListener {
    private static final long serialVersionUID = 1L;
    private JPanel cardPanel;
    private CardLayout cardLayout;
    private int screenWidth = Toolkit.getDefaultToolkit().getScreenSize().width;
    private int screenHeight = Toolkit.getDefaultToolkit().getScreenSize().height;
    private ToolView toolView;
    private ComponentGraph componentGraphForSpec;

    public ComponentTree(ToolView toolView, ComponentGraph componentGraphForSpec, ComponentGraph componentGraphForHiera) {
        this.componentGraphForSpec = componentGraphForSpec;
        this.toolView = toolView;
        Container content = getContentPane();
        content.setLayout(new BorderLayout());
        cardPanel = new JPanel();
        cardLayout = new CardLayout();
        cardPanel.setLayout(cardLayout);

        DefaultMutableTreeNode rootForSpec = new DefaultMutableTreeNode("由谱聚类得到的" + componentGraphForSpec.getSystemName() + "系统组件树");
        DefaultMutableTreeNode rootForHiera = new DefaultMutableTreeNode("由层次聚类得到的" + componentGraphForSpec.getSystemName() + "系统组件树");

        for (ComponentNode componentNode : componentGraphForSpec.getNodes()) {
            DefaultMutableTreeNode node = new DefaultMutableTreeNode(componentNode.getNodeName());
            rootForSpec.add(node);
            for (ModuleNode moduleNode : componentNode.getIncludedModules()) {
                DefaultMutableTreeNode childNode = new DefaultMutableTreeNode(moduleNode.getNodeName());
                node.add(childNode);
                for (FileNode fileNode : moduleNode.getIncludedFiles()) {
                    DefaultMutableTreeNode grandchildNode = new DefaultMutableTreeNode(fileNode.getNodeName());
                    childNode.add(grandchildNode);
                }
            }
        }
        for (ComponentNode componentNode : componentGraphForHiera.getNodes()) {
            DefaultMutableTreeNode node = new DefaultMutableTreeNode(componentNode.getNodeName());
            rootForHiera.add(node);
            for (ModuleNode moduleNode : componentNode.getIncludedModules()) {
                DefaultMutableTreeNode childNode = new DefaultMutableTreeNode(moduleNode.getNodeName());
                node.add(childNode);
                for (FileNode fileNode : moduleNode.getIncludedFiles()) {
                    DefaultMutableTreeNode grandchildNode = new DefaultMutableTreeNode(fileNode.getNodeName());
                    childNode.add(grandchildNode);
                }
            }
        }


        JPanel panelForSpec = new JPanel();
        JPanel panelForButton1 = new JPanel();
        panelForSpec.setBackground(Color.WHITE);
        panelForSpec.setPreferredSize(new Dimension(800, 450));
        panelForSpec.setLayout(new BorderLayout());

        JTree treeForSpec = new JTree(rootForSpec);
        JScrollPane scrollPaneForSpec = new JScrollPane(treeForSpec);
        JButton button1 = new JButton("切换到层次聚类");
        JButton buttonForReturn1 = new JButton("重新选取项目");
        JButton buttonForResult1 = new JButton("显示结果文件位置");
        JButton buttonForExit1 = new JButton("退出");
        button1.addActionListener(this);
        buttonForReturn1.addActionListener(this);
        buttonForResult1.addActionListener(this);
        buttonForExit1.addActionListener(this);
        panelForButton1.add(button1);
        panelForButton1.add(buttonForReturn1);
        panelForButton1.add(buttonForResult1);
        panelForButton1.add(buttonForExit1);

        panelForSpec.add(scrollPaneForSpec, BorderLayout.CENTER);
        panelForSpec.add(panelForButton1, BorderLayout.SOUTH);


        JPanel panelForHiera = new JPanel();
        JPanel panelForButton2 = new JPanel();
        panelForHiera.setBackground(Color.WHITE);
        panelForHiera.setPreferredSize(new Dimension(800, 450));
        panelForHiera.setLayout(new BorderLayout());

        JTree treeForHiera = new JTree(rootForHiera);
        JScrollPane scrollPaneForHiera = new JScrollPane(treeForHiera);
        JButton button2 = new JButton("切换到谱聚类");
        JButton buttonForReturn2 = new JButton("重新选取项目");
        JButton buttonForResult2 = new JButton("显示结果文件位置");
        JButton buttonForExit2 = new JButton("退出");
        button2.addActionListener(this);
        buttonForReturn2.addActionListener(this);
        buttonForResult2.addActionListener(this);
        buttonForExit2.addActionListener(this);
        panelForButton2.add(button2);
        panelForButton2.add(buttonForReturn2);
        panelForButton2.add(buttonForResult2);
        panelForButton2.add(buttonForExit2);

        panelForHiera.add(scrollPaneForHiera, BorderLayout.CENTER);
        panelForHiera.add(panelForButton2, BorderLayout.SOUTH);


        cardPanel.add(panelForSpec, "谱聚类结果");
        cardPanel.add(panelForHiera, "层次聚类结果");

        content.add(cardPanel, BorderLayout.CENTER);
        setTitle("聚类结果");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1000, 562);
        setLocation((screenWidth - 1000) / 2, (screenHeight - 562) / 2);
        setLocationRelativeTo(null);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        switch (e.getActionCommand()) {
            case "切换到层次聚类":
                cardLayout.show(cardPanel, "层次聚类结果");
                break;
            case "切换到谱聚类":
                cardLayout.show(cardPanel, "谱聚类结果");
                break;
            case "重新选取项目":
                toolView.setVisible(true);
                this.dispose();
                break;
            case "退出":
                System.exit(0);
            case "显示结果文件位置":
                try {
                    Runtime.getRuntime().exec("explorer.exe /select," + componentGraphForSpec.getResultFolder());
                } catch (IOException exc) {
                    exc.printStackTrace();
                }
                break;
        }
    }
}
