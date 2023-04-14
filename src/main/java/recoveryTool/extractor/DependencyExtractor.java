package recoveryTool.extractor;


import recoveryTool.extractor.graph.DependencyType;
import recoveryTool.extractor.graph.FileEdge;
import recoveryTool.extractor.graph.FileNode;
import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.StringUtils;
import org.eclipse.jdt.core.JavaCore;
import org.eclipse.jdt.core.dom.*;

import java.io.File;
import java.util.*;


public class DependencyExtractor {

    private DependencyExtractor() {
    }

    private static DependencyExtractor dependencyExtractor = null;

    //静态工厂方法
    public static DependencyExtractor getInstance() {
        if (dependencyExtractor == null) {
            dependencyExtractor = new DependencyExtractor();
        }
        return dependencyExtractor;
    }


    private FileGraphGenerator fileGraphGenerator = FileGraphGenerator.getInstance();
    private List<FileEdge> fileEdgeList;
    private Map<String, FileNode> nodeMap;
    private MyVisitor myVisitor = null;


    /**
     * 生成指定文件的抽象语法树
     *
     * @param file 待生成抽象语法树的文件
     * @return 抽象语法树
     */
    public CompilationUnit generateAST(File file) {
        CompilationUnit ast;

        // 1. 读取源文件代码
        String src = null;
        CompilationUnit astRoot = null;
        try {
            src = FileUtils.readFileToString(file, "utf8");
        } catch (Exception e) {
            e.printStackTrace();
        }
        if (StringUtils.isBlank(src)) {
            System.out.println("源文件为空");
        }

        // 3. 根据规范创建ASTParser（抽象语法树解析器）
        ASTParser astParser = ASTParser.newParser(AST.JLS19);
        // 4. 创建编译参数配置
        Map<String, String> compilerOptions = JavaCore.getOptions();
        // 5. 指定编译参数，1.8 jdk
        JavaCore.setComplianceOptions(JavaCore.VERSION_1_8, compilerOptions);
        astParser.setCompilerOptions(compilerOptions);
        astParser.setSource(src.toCharArray());
        astParser.setKind(ASTParser.K_COMPILATION_UNIT);
        astParser.setResolveBindings(true);
        astParser.setBindingsRecovery(true);
        astParser.setStatementsRecovery(true);

        astParser.setEnvironment(null, null, null, true);
        astParser.setUnitName(file.getName());

        // 6. 创建编辑单元（抽象语法树根节点）
        ast = (CompilationUnit) astParser.createAST(null);


        return ast;
    }

    /**
     * 分析源文件，并生成依赖边
     */
    public void getEdge() {
        if (fileGraphGenerator.getFileGraph().getEdges() == null) {
            fileGraphGenerator.getFileGraph().setEdges(new ArrayList<FileEdge>());
        }
        fileEdgeList = fileGraphGenerator.getFileGraph().getEdges();
        nodeMap = fileGraphGenerator.getFileGraph().getNodes();
        for (File fileA : fileGraphGenerator.getFileList()) {
            for (File fileB : fileGraphGenerator.getFileList()) {
                if (fileA == fileB || fileB.getName().equals("Main.java") || fileA.getName().equals("Main.java")) {
                    continue;
                }
                CompilationUnit compilationUnitA = generateAST(fileA);
                CompilationUnit compilationUnitB = generateAST(fileB);

                String fullPathA = fileA.getAbsolutePath();
                String fullPathB = fileB.getAbsolutePath();
                FileNode fromNode = nodeMap.get(fullPathA);
                FileNode toNode = nodeMap.get(fullPathB);


                Map<DependencyType, Integer> map = new HashMap<DependencyType, Integer>();
                int count = 0;
                //判断继承与实现关系
                if (isSubclass(compilationUnitA, compilationUnitB) || isImplementation(compilationUnitA, compilationUnitB)) {
                    map.put(DependencyType.OtherAssociation, 1);
                }
                //判断关联关系
                count = countCouplingAndAssociation(compilationUnitA, compilationUnitB);
                if (count != 0) {
                    map.put(DependencyType.OtherAssociation, count);
                    count = 0;
                }
                //判断函数调用关系
                count = countMethodInvocations(compilationUnitA, compilationUnitB);
                if (count != 0) {
                    map.put(DependencyType.Call, count);
                    count = 0;
                }
                //判断实例化关系
                count = countInstances(compilationUnitA, compilationUnitB);
                if (count != 0) {
                    map.put(DependencyType.Instantiation, count);
                    count = 0;
                }
                //判断参数耦合关系
                count = countMethodParameterBType(compilationUnitA, compilationUnitB);
                if (count != 0) {
                    map.put(DependencyType.Parameter, count);
                    count = 0;
                }
                //判断返回耦合关系
                count = countMethodReturnBType(compilationUnitA, compilationUnitB);
                if (count != 0) {
                    map.put(DependencyType.Return, count);
                    count = 0;
                }
                //判断变量声明耦合关系
                count = countVariables(compilationUnitA, compilationUnitB);
                if (count != 0) {
                    map.put(DependencyType.DeclarationType, count);
                    count = 0;
                }
                //判断引用耦合关系
                count = countImported(compilationUnitA, compilationUnitB);
                if (count != 0) {
                    map.put(DependencyType.Import, count);
                    count = 0;
                }
                if (!map.isEmpty()) {
//                    System.out.println(fromNode.getNodeName() + " to " + toNode.getNodeName() + " : " + map);
                    FileEdge fileEdge = new FileEdge();
                    fileEdge.setFromNode(fromNode);
                    fileEdge.setToNode(toNode);
                    fileEdge.setType(map);
                    fileEdgeList.add(fileEdge);
                    fromNode.getOutFileEdges().add(fileEdge);
                    toNode.getInFileEdges().add(fileEdge);
                }
            }

        }

    }

    /**
     * 判断类A是否继承于类B,A是否是B的子类
     *
     * @param classA 类A对应的抽象语法树
     * @param classB 类B对应的抽象语法树
     * @return 是否存在继承关系
     */
    private boolean isSubclass(CompilationUnit classA, CompilationUnit classB) {

        // 获取TypeDeclaration
        if (!(classA.types().get(0) instanceof TypeDeclaration) || !(classB.types().get(0) instanceof TypeDeclaration)) {
            return false;
        }
        TypeDeclaration typeA = (TypeDeclaration) classA.types().get(0);
        TypeDeclaration typeB = (TypeDeclaration) classB.types().get(0);

        Type superClass = typeA.getSuperclassType();
        if (superClass != null) {
            String superClassName = superClass.toString();
            if (superClassName.equals(typeB.getName().toString())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断类A是否实现类B,A是否是B的子类
     *
     * @param classA 类A对应的抽象语法树
     * @param classB 类B对应的抽象语法树
     * @return 是否存在实现关系
     */
    private boolean isImplementation(CompilationUnit classA, CompilationUnit classB) {

        // 获取TypeDeclaration
        if (!(classA.types().get(0) instanceof TypeDeclaration) || !(classB.types().get(0) instanceof TypeDeclaration)) {
            return false;
        }
        TypeDeclaration typeA = (TypeDeclaration) classA.types().get(0);
        TypeDeclaration typeB = (TypeDeclaration) classB.types().get(0);

        boolean implementsB = false;
        if (typeA != null && typeB != null) {
            // 遍历A的接口
            for (Object interfaceType : typeA.superInterfaceTypes()) {
                if (interfaceType instanceof TypeDeclaration) {
                    TypeDeclaration interfaceTypeDeclaration = (TypeDeclaration) interfaceType;
                    // 判断接口是否为B或者B的子接口
                    if (interfaceTypeDeclaration.getName().getIdentifier().equals(typeB.getName().getIdentifier())) {
                        implementsB = true;
                    }
                } else if (interfaceType instanceof SimpleType) {
                    SimpleType interfaceTypeDeclaration = (SimpleType) interfaceType;
                    // 判断接口是否为B或者B的子接口
                    if (interfaceTypeDeclaration.getName().getFullyQualifiedName().equals(typeB.getName().getFullyQualifiedName())) {
                        implementsB = true;
                    }
                }
            }
        }
        return implementsB;
    }

    private int dfs(Type aType, CompilationUnit classB, int cnt, int deep) {
        ITypeBinding aTypeBinding = aType.resolveBinding();
        String aTypeName = aTypeBinding.getQualifiedName();
        if (classB.types().get(0) instanceof TypeDeclaration) {
            TypeDeclaration[] typesB = (TypeDeclaration[]) classB.types().toArray(new TypeDeclaration[0]);
            // 遍历所有的类声明
            for (TypeDeclaration typeB : typesB) {
                // 判断类型信息是否为B
                ITypeBinding bTypeBinding = typeB.resolveBinding();
                String bTypeName = bTypeBinding.getQualifiedName();
                if ((aTypeName.equals(bTypeName)) || (deep != 0 && aTypeName.equals(bTypeName.subSequence(bTypeName.lastIndexOf(".") + 1, bTypeName.length())))) {
                    // 如果类型相同，则存在组合或关联关系
                    cnt++;
                }
            }
        } else {
            EnumDeclaration[] typesB = (EnumDeclaration[]) classB.types().toArray(new EnumDeclaration[0]);
            // 遍历所有的类声明
            for (EnumDeclaration typeB : typesB) {
                // 判断类型信息是否为B
                ITypeBinding bTypeBinding = typeB.resolveBinding();
                String bTypeName = bTypeBinding.getQualifiedName();
                if ((aTypeName.equals(bTypeName)) || (deep != 0 && aTypeName.equals(bTypeName.subSequence(bTypeName.lastIndexOf(".") + 1, bTypeName.length())))) {
                    // 如果类型相同，则存在组合或关联关系
                    cnt++;
                }
            }

        }
        if (aType.isParameterizedType()) {
            ParameterizedType aTmpType = (ParameterizedType) aType;
            for (Object type : aTmpType.typeArguments()) {
                ITypeBinding bbTypeBinding = ((Type) type).resolveBinding();
                if (type instanceof Type) {
                    cnt = dfs((Type) type, classB, cnt, deep + 1);
                }
            }

        }
        return cnt;
    }

    /**
     * 判断类A与类B关联，并输出关联次数
     *
     * @param classA 类A对应的抽象语法树
     * @param classB 类B对应的抽象语法树
     * @return 关联次数
     */
    private int countCouplingAndAssociation(CompilationUnit classA, CompilationUnit classB) {
        // 获取A和B中的所有类声明
        if (!(classA.types().get(0) instanceof TypeDeclaration)) {
            return 0;
        }
        //计算关联次数
        int cnt = 0;
        TypeDeclaration[] typesA = (TypeDeclaration[]) classA.types().toArray(new TypeDeclaration[0]);

        // 遍历所有的类声明
        for (TypeDeclaration typeA : typesA) {
            // 获取A中的所有FieldDeclaration
            FieldDeclaration[] aFields = typeA.getFields();
            for (FieldDeclaration aField : aFields) {
                // 获取FieldDeclaration的类型信息
                cnt = dfs(aField.getType(), classB, cnt, 0);
            }
        }
        return cnt;
    }

    /**
     * 判断类A调用类B中函数，并输出次数
     *
     * @param classA 类A对应的抽象语法树
     * @param classB 类B对应的抽象语法树
     * @return 关联次数
     */
    private int countMethodInvocations(CompilationUnit classA, CompilationUnit classB) {
        if (!(classA.types().get(0) instanceof TypeDeclaration) || !(classB.types().get(0) instanceof TypeDeclaration)) {
            return 0;
        }
        MyVisitor visitor = new MyVisitor(classB);
        classA.accept(visitor);
        return visitor.getMethodCount();
    }

    /**
     * 判断类A中是否有B类型的参数，并输出次数
     *
     * @param classA 类A对应的抽象语法树
     * @param classB 类B对应的抽象语法树
     * @return 参数为B的个数
     */
    private int countMethodParameterBType(CompilationUnit classA, CompilationUnit classB) {
        if (!(classA.types().get(0) instanceof TypeDeclaration) || !(classB.types().get(0) instanceof TypeDeclaration)) {
            return 0;
        }
        TypeDeclaration[] typesA = (TypeDeclaration[]) classA.types().toArray(new TypeDeclaration[0]);
        TypeDeclaration[] typesB = (TypeDeclaration[]) classB.types().toArray(new TypeDeclaration[0]);
        int count = 0;
        for (TypeDeclaration aType : typesA) {
            MethodDeclaration[] methods = aType.getMethods();
            for (MethodDeclaration method : methods) {
                if (method.parameters() != null) {
                    for (Object parameter : method.parameters()) {
                        if (parameter instanceof SingleVariableDeclaration) {
                            SingleVariableDeclaration var = (SingleVariableDeclaration) parameter;
                            if (var.getType().resolveBinding() != null
                                    && var.getType().resolveBinding().getQualifiedName().equals(typesB[0].resolveBinding().getQualifiedName())) {
                                count++;
                            }
                        }
                    }
                }
            }
        }
        return count;
    }

    /**
     * 判断类A中是否有B类型的返回，并输出次数
     *
     * @param classA 类A对应的抽象语法树
     * @param classB 类B对应的抽象语法树
     * @return 返回为B的个数
     */
    private int countMethodReturnBType(CompilationUnit classA, CompilationUnit classB) {
        if (!(classA.types().get(0) instanceof TypeDeclaration) || !(classB.types().get(0) instanceof TypeDeclaration)) {
            return 0;
        }
        TypeDeclaration[] typesA = (TypeDeclaration[]) classA.types().toArray(new TypeDeclaration[0]);
        TypeDeclaration[] typesB = (TypeDeclaration[]) classB.types().toArray(new TypeDeclaration[0]);
        int count = 0;
        for (TypeDeclaration aType : typesA) {
            MethodDeclaration[] methods = aType.getMethods();
            for (MethodDeclaration method : methods) {
                if (method.getReturnType2() != null && method.getReturnType2().resolveBinding() != null
                        && method.getReturnType2().resolveBinding().getQualifiedName().equals(typesB[0].resolveBinding().getQualifiedName())) {
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * 判断类A中是否有B类型的实例化，并输出次数
     *
     * @param classA 类A对应的抽象语法树
     * @param classB 类B对应的抽象语法树
     * @return 返回为B的个数
     */
    private int countInstances(CompilationUnit classA, CompilationUnit classB) {
        if (!(classA.types().get(0) instanceof TypeDeclaration) || !(classB.types().get(0) instanceof TypeDeclaration)) {
            return 0;
        }
        MyVisitor myVisitor = new MyVisitor(classB);
        classA.accept(myVisitor);
        return myVisitor.getInstanceCount();
    }

    /**
     * 判断类A中是否有B类型的变量声明，并输出次数
     *
     * @param classA 类A对应的抽象语法树
     * @param classB 类B对应的抽象语法树
     * @return 变量为B的个数
     */
    private int countVariables(CompilationUnit classA, CompilationUnit classB) {
        if (!(classA.types().get(0) instanceof TypeDeclaration) || !(classB.types().get(0) instanceof TypeDeclaration)) {
            return 0;
        }
        MyVisitor myVisitor = new MyVisitor(classB);
        classA.accept(myVisitor);
        return myVisitor.getVariableCount();
    }

    /**
     * 判断类A中是否有B类型的引用，并输出次数
     *
     * @param classA 类A对应的抽象语法树
     * @param classB 类B对应的抽象语法树
     * @return 返回引用B的个数
     */
    private int countImported(CompilationUnit classA, CompilationUnit classB) {
        if (!(classA.types().get(0) instanceof TypeDeclaration) || !(classB.types().get(0) instanceof TypeDeclaration)) {
            return 0;
        }
        int count = 0;
        for (Object obj : classA.imports()) {
            if (obj instanceof ImportDeclaration) {
                ImportDeclaration imp = (ImportDeclaration) obj;
                if ((classB.getPackage() != null)) {
                    if (imp.getName().getFullyQualifiedName().equals(classB.getPackage().getName().getFullyQualifiedName() + "." + ((TypeDeclaration) classB.types().get(0)).getName())) {
                        count++;
                    }
                }

            }
        }
        return count;
    }


    /**
     * 重写visit方法，以便完全遍历语法树
     */
    private class MyVisitor extends ASTVisitor {
        private int methodCount = 0;
        private int instanceCount = 0;
        private int variableCount = 0;
        private CompilationUnit classB;

        public MyVisitor(CompilationUnit B) {
            this.classB = B;
        }

        @Override
        public boolean visit(MethodInvocation node) {
            TypeDeclaration typeB = (TypeDeclaration) classB.types().get(0);
            if (node.getExpression() != null) {
                ITypeBinding methodBinding = node.getExpression().resolveTypeBinding();
                if (methodBinding != null) {
                    if (methodBinding.getQualifiedName().equals(typeB.resolveBinding().getQualifiedName())) {
                        methodCount++;
                    }
                }
            }

            return true;
        }


        @Override
        public boolean visit(ClassInstanceCreation node) {
            TypeDeclaration typeB = (TypeDeclaration) classB.types().get(0);
            Type type = node.getType();
            if (type instanceof SimpleType) {
                String typeName = ((SimpleType) type).getName().getFullyQualifiedName();
                if (typeName.equals(typeB.getName().getFullyQualifiedName())) {
                    instanceCount++;
                }
            }
            return true;
        }

        @Override
        public boolean visit(SuperConstructorInvocation node) {
            TypeDeclaration typeB = (TypeDeclaration) classB.types().get(0);
            IMethodBinding binding = node.resolveConstructorBinding();
            if (binding != null) {
                String typeName = binding.getDeclaringClass().getQualifiedName();
                if (typeName.equals(typeB.resolveBinding().getQualifiedName())) {
                    instanceCount++;
                }
            }
            return true;
        }

        @Override
        public boolean visit(VariableDeclarationStatement node) {
            TypeDeclaration typeB = (TypeDeclaration) classB.types().get(0);
            if (node.getType().resolveBinding() != null && typeB.resolveBinding() != null) {
                if (node.getType().resolveBinding().getQualifiedName().equals(typeB.resolveBinding().getQualifiedName())) {
                    variableCount++;
                }
            }

            return super.visit(node);
        }

        public int getMethodCount() {
            return methodCount;
        }

        public int getInstanceCount() {
            return instanceCount;
        }

        public int getVariableCount() {
            return variableCount;
        }
    }
}
