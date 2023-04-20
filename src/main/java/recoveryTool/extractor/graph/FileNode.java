package recoveryTool.extractor.graph;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class FileNode {
    private String nodeName;
    private List<FileEdge> inFileEdges;
    private List<FileEdge> outFileEdges;
    private List<String> path;//相对于项目根目录的父目录路径
    private String absolutePath;//文件的绝对路径
    private String parentPath;//项目的父目录
    private String relativePath;//相对于根目录的路径
    private int validLine;


    public FileNode(File file, String folderPath) {
        int rootListSize = new ArrayList<String>(Arrays.asList(folderPath.split("\\\\"))).size();
        List<String> rootList = new ArrayList<String>(Arrays.asList(folderPath.split("\\\\")));
        this.parentPath = file.getParent();
        List<String> list = new ArrayList<String>(Arrays.asList(parentPath.split("\\\\")));
        this.path = list.subList(rootListSize - 1, list.size());
        if (folderPath.endsWith("\\")) {
            this.relativePath = file.getAbsolutePath().substring(folderPath.length());
        } else {
            this.relativePath = file.getAbsolutePath().substring(folderPath.length() + 1);
        }
        if (relativePath.lastIndexOf('\\') == -1) {
            relativePath = list.get(rootListSize - 1) + "\\";
        } else {
            relativePath = relativePath.substring(0, relativePath.lastIndexOf('\\') + 1);
        }
        this.nodeName = file.getName();
        this.inFileEdges = new ArrayList<FileEdge>();
        this.outFileEdges = new ArrayList<FileEdge>();
        this.validLine = 0;
        this.absolutePath = file.getAbsolutePath();
    }

    public void setInFileEdges(List<FileEdge> inFileEdges) {
        this.inFileEdges = inFileEdges;
    }

    public void setOutFileEdges(List<FileEdge> outFileEdges) {
        this.outFileEdges = outFileEdges;
    }

    public void setAbsolutePath(String absolutePath) {
        this.absolutePath = absolutePath;
    }

    public void setParentPath(String parentPath) {
        this.parentPath = parentPath;
    }

    public void setNodeName(String nodeName) {
        this.nodeName = nodeName;
    }

    public String getRelativePath() {
        return relativePath;
    }


    public void setInEdges(List<FileEdge> inFileEdges) {
        this.inFileEdges = inFileEdges;
    }

    public void setOutEdges(List<FileEdge> outFileEdges) {
        this.outFileEdges = outFileEdges;
    }

    public void setPath(List<String> path) {
        this.path = path;
    }

    public void setValidLine(int validLine) {
        this.validLine = validLine;
    }

    public String getNodeName() {
        return nodeName;
    }

    public List<FileEdge> getInFileEdges() {
        return inFileEdges;
    }

    public List<FileEdge> getOutFileEdges() {
        return outFileEdges;
    }

    public List<String> getPath() {
        return path;
    }

    public String getAbsolutePath() {
        return absolutePath;
    }

    public int getValidLine() {
        return validLine;
    }

    public String getParentPath() {
        return parentPath;
    }

}
