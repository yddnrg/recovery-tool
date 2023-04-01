package recoveryTool.extractor;


public class DirExtractor {
    private DirExtractor() {
    }

    private static DirExtractor dirExtractor = null;

    //静态工厂方法
    public static DirExtractor getInstance() {
        if (dirExtractor == null) {
            dirExtractor = new DirExtractor();
        }
        return dirExtractor;
    }
    /**
     * 分析编译文件，并生成依赖边
     */
    public void getEdge() {


    }
}
