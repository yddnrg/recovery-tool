package recoveryTool.extractor;


public class CompileExtractor {
    private CompileExtractor() {
    }

    private static CompileExtractor compileExtractor = null;

    //静态工厂方法
    public static CompileExtractor getInstance() {
        if (compileExtractor == null) {
            compileExtractor = new CompileExtractor();
        }
        return compileExtractor;
    }
    /**
     * 分析编译文件，并生成依赖边
     */
    public void getEdge() {


    }
}