package recoveryTool.extractor;


import org.apache.commons.math3.util.Pair;
import org.eclipse.cdt.core.dom.ast.*;
import org.eclipse.cdt.core.dom.ast.IBinding;
import org.eclipse.cdt.core.dom.ast.cpp.*;
import org.eclipse.cdt.core.dom.ast.gnu.cpp.GPPLanguage;
import org.eclipse.cdt.core.index.IIndex;
import org.eclipse.cdt.core.model.ILanguage;
import org.eclipse.cdt.core.parser.*;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTBaseSpecifier;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTCompositeTypeSpecifier;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPVariable;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.jdt.core.dom.ASTVisitor;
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


    /**
     * 生成指定文件的抽象语法树
     *
     * @param file 待生成抽象语法树的文件
     * @return 抽象语法树
     */
    public CompilationUnit generateASTFromJava(File file, String folderPath, String compilePath) {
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

        String[] classPathEntries = {compilePath};
        String[] sourcePathEntries = {folderPath};
        astParser.setEnvironment(classPathEntries, sourcePathEntries, null, true);
        astParser.setUnitName(file.getName());

        // 6. 创建编辑单元（抽象语法树根节点）
        ast = (CompilationUnit) astParser.createAST(null);


        return ast;
    }

    /**
     * 分析源文件，并生成依赖边
     */
    public void getEdgeForJava(String folderPath, String compilePath) {
        if (fileGraphGenerator.getFileGraph().getEdges() == null) {
            fileGraphGenerator.getFileGraph().setEdges(new ArrayList<FileEdge>());
        }
        fileEdgeList = fileGraphGenerator.getFileGraph().getEdges();
        nodeMap = fileGraphGenerator.getFileGraph().getNodes();
        List<CompilationUnit> compilationUnits = new ArrayList<>();
        Map<String, FileNode> astNodeMap = new HashMap<>();

        for (File file : fileGraphGenerator.getFileList()) {
            FileNode fileNode = nodeMap.get(file.getAbsolutePath());
            CompilationUnit compilationUnit = generateASTFromJava(file, folderPath, compilePath);
            compilationUnits.add(compilationUnit);
            if (compilationUnit.types().size() != 0) {
                for (Object obj : compilationUnit.types())
                    if (obj instanceof TypeDeclaration) {
                        TypeDeclaration typeDeclaration = (TypeDeclaration) obj;
                        ITypeBinding typeBinding = typeDeclaration.resolveBinding();
                        String name = typeBinding.getQualifiedName();
                        astNodeMap.put(name, fileNode);

                    } else if (obj instanceof EnumDeclaration) {
                        EnumDeclaration enumDeclaration = (EnumDeclaration) obj;
                        ITypeBinding typeBinding = enumDeclaration.resolveBinding();
                        String name = typeBinding.getQualifiedName();
                        astNodeMap.put(name, fileNode);

                    } else if (obj instanceof AnnotationTypeDeclaration) {
                        AnnotationTypeDeclaration annotationTypeDeclaration = (AnnotationTypeDeclaration) obj;
                        ITypeBinding typeBinding = annotationTypeDeclaration.resolveBinding();
                        String name = typeBinding.getQualifiedName();
                        astNodeMap.put(name, fileNode);

                    }
            }
        }
        int size = compilationUnits.size();
        Map<Pair<FileNode, FileNode>, FileEdge> existEdge = new HashMap<Pair<FileNode, FileNode>, FileEdge>();
        for (int i = 0; i < size; i++) {
            CompilationUnit compilationUnit = compilationUnits.get(i);
            FileNode fromNode = nodeMap.get(fileGraphGenerator.getFileList().get(i).getAbsolutePath());
            if (fromNode.getNodeName().equals("KeymapManagerImpl.java")) {
                fromNode = fromNode;
            }

            //判断继承关系
            List<String> superClasses = getSuperClasses(compilationUnit);
            generateEdgeByType(superClasses, DependencyType.OtherAssociation, fromNode, astNodeMap, existEdge);

            //判断实现关系
            List<String> implementations = getImplementations(compilationUnit);
            generateEdgeByType(implementations, DependencyType.OtherAssociation, fromNode, astNodeMap, existEdge);

            //判断关联关系
            List<String> associations = getAssociations(compilationUnit);
            generateEdgeByType(associations, DependencyType.OtherAssociation, fromNode, astNodeMap, existEdge);

            //判断函数调用关系
            List<String> methodCalls = getMethodCalls(compilationUnit);
            generateEdgeByType(methodCalls, DependencyType.Call, fromNode, astNodeMap, existEdge);

            //判断实例化关系
            List<String> instances = getInstances(compilationUnit);
            generateEdgeByType(instances, DependencyType.Instantiation, fromNode, astNodeMap, existEdge);

            //判断参数耦合关系
            List<String> methodParameters = getMethodParameters(compilationUnit);
            generateEdgeByType(methodParameters, DependencyType.Parameter, fromNode, astNodeMap, existEdge);

            //判断返回耦合关系
            List<String> methodReturns = getMethodReturns(compilationUnit);
            generateEdgeByType(methodReturns, DependencyType.Return, fromNode, astNodeMap, existEdge);

            //判断函数注解关系
            List<String> methodAnnotations = getMethodAnnotations(compilationUnit);
            generateEdgeByType(methodAnnotations, DependencyType.Parameter, fromNode, astNodeMap, existEdge);

            //判断变量声明耦合关系
            List<String> variables = getVariables(compilationUnit);
            generateEdgeByType(variables, DependencyType.DeclarationType, fromNode, astNodeMap, existEdge);

            //判断引用耦合关系
            List<String> importClasses = getImportClasses(compilationUnit);
            generateEdgeByType(importClasses, DependencyType.Import, fromNode, astNodeMap, existEdge);

        }


    }

    private void generateEdgeByType(List<String> dependencies, DependencyType type, FileNode fromNode, Map<String, FileNode> astNodeMap, Map<Pair<FileNode, FileNode>, FileEdge> existEdge) {
        for (String dependency : dependencies) {
            FileNode toNode = astNodeMap.get(dependency);
            if (toNode != null && !fromNode.equals(toNode)) {
                Pair<FileNode, FileNode> twoPoint = new Pair<FileNode, FileNode>(fromNode, toNode);
                FileEdge fileEdge = existEdge.get(twoPoint);
                if (fileEdge == null) {
                    fileEdge = new FileEdge();
                    Map<DependencyType, Integer> map = new HashMap<DependencyType, Integer>();
                    map.put(type, 1);
                    fileEdge.setFromNode(fromNode);
                    fileEdge.setToNode(toNode);
                    fileEdge.setType(map);
                    fileEdgeList.add(fileEdge);
                    existEdge.put(twoPoint, fileEdge);
                    fromNode.getOutFileEdges().add(fileEdge);
                    toNode.getInFileEdges().add(fileEdge);
                } else {
                    Map<DependencyType, Integer> map = fileEdge.getType();
                    Integer count = map.get(type);
                    if (count != null) {
                        count++;
                        map.put(type, count);
                    } else {
                        map.put(type, 1);
                    }
                }
            }
        }
    }

    /**
     * 判断类A是否继承于类B,A是否是B的子类
     *
     * @param classA 类A对应的抽象语法树
     * @return A父类的名字列表
     */
    private List<String> getSuperClasses(CompilationUnit classA) {
        List<String> ans = new ArrayList<String>();
        // 获取TypeDeclaration
        for (Object obj : classA.types()) {
            if (obj instanceof TypeDeclaration) {
                TypeDeclaration typeA = (TypeDeclaration) obj;
                Type superClass = typeA.getSuperclassType();
                if (superClass != null) {
                    ITypeBinding typeBinding = superClass.resolveBinding();
                    if (typeBinding != null) {
                        String superClassName = typeBinding.getQualifiedName();
                        ans.add(superClassName);
                    } else {
                        System.out.println("superClass binding is null");
                    }

                }
            }
        }
        return ans;
    }

    /**
     * 判断类A是否实现类B,A是否是B的子类
     *
     * @param classA 类A对应的抽象语法树
     * @return 是否存在实现关系
     */
    private List<String> getImplementations(CompilationUnit classA) {
        List<String> ans = new ArrayList<String>();
        // 获取TypeDeclaration
        for (Object obj : classA.types()) {
            if (obj instanceof TypeDeclaration) {
                TypeDeclaration typeA = (TypeDeclaration) obj;
                if (typeA != null) {
                    // 遍历A的接口
                    for (Object interfaceType : typeA.superInterfaceTypes()) {
                        if (interfaceType instanceof TypeDeclaration) {
                            TypeDeclaration interfaceTypeDeclaration = (TypeDeclaration) interfaceType;
                            ITypeBinding typeBinding = interfaceTypeDeclaration.resolveBinding();
                            if (typeBinding != null) {
                                ans.add(typeBinding.getQualifiedName());
                            } else {
                                System.out.println("implementation binding is null");
                            }

                        } else if (interfaceType instanceof SimpleType) {
                            SimpleType interfaceTypeDeclaration = (SimpleType) interfaceType;
                            ITypeBinding typeBinding = interfaceTypeDeclaration.resolveBinding();
                            if (typeBinding != null) {
                                ans.add(typeBinding.getQualifiedName());
                            } else {
                                System.out.println("implementation binding is null");
                            }
                        }
                    }
                    for (Object modifier : typeA.modifiers()) {
                        if (modifier instanceof MarkerAnnotation) {
                            MarkerAnnotation annotation = (MarkerAnnotation) modifier;
                            org.eclipse.jdt.core.dom.ITypeBinding binding = annotation.resolveTypeBinding();
                            ans.add(binding.getQualifiedName());
                        }
                    }
                }
            } else if (obj instanceof AnnotationTypeDeclaration) {
                AnnotationTypeDeclaration typeA = (AnnotationTypeDeclaration) obj;
                for (Object modifier : typeA.modifiers()) {
                    if (modifier instanceof MarkerAnnotation) {
                        MarkerAnnotation annotation = (MarkerAnnotation) modifier;
                        org.eclipse.jdt.core.dom.ITypeBinding binding = annotation.resolveTypeBinding();
                        ans.add(binding.getQualifiedName());
                    }
                }
            }
        }
        return ans;
    }

    private void dfs(Type aType, int deep, List<String> ans) {
        ITypeBinding aTypeBinding = aType.resolveBinding();
        if (aTypeBinding != null) {
            String aTypeName = aTypeBinding.getQualifiedName();
            ans.add(aTypeName);
        } else {
            System.out.println("association binding is null");
        }

        if (aType.isParameterizedType()) {
            ParameterizedType aTmpType = (ParameterizedType) aType;
            for (Object type : aTmpType.typeArguments()) {
                if (type instanceof Type) {
                    dfs((Type) type, deep + 1, ans);
                }
            }
        }
    }

    /**
     * 判断类A与类B关联，并输出关联次数
     *
     * @param classA 类A对应的抽象语法树
     * @return 关联次数
     */
    private List<String> getAssociations(CompilationUnit classA) {
        List<String> ans = new ArrayList<String>();
        // 获取TypeDeclaration
        for (Object obj : classA.types()) {
            if (obj instanceof TypeDeclaration) {
                TypeDeclaration typeA = (TypeDeclaration) obj;
                FieldDeclaration[] aFields = typeA.getFields();
                for (FieldDeclaration aField : aFields) {
                    // 获取FieldDeclaration的类型信息
                    dfs(aField.getType(), 0, ans);
                }
            } else if (obj instanceof AnnotationTypeDeclaration) {
                AnnotationTypeDeclaration typeA = (AnnotationTypeDeclaration) obj;
                for (Object element : typeA.bodyDeclarations()) {
                    if (element instanceof AnnotationTypeMemberDeclaration) {
                        AnnotationTypeMemberDeclaration memberDeclaration = (AnnotationTypeMemberDeclaration) element;
                        ITypeBinding binding = memberDeclaration.getType().resolveBinding();
                        ans.add(binding.getQualifiedName());
                    }
                }
            }
        }
        return ans;
    }

    /**
     * 判断类A调用类B中函数，并输出次数
     *
     * @param classA 类A对应的抽象语法树
     * @return 关联次数
     */
    private List<String> getMethodCalls(CompilationUnit classA) {
        List<String> ans = new ArrayList<String>();
        // 获取TypeDeclaration
        if (classA.types().size() == 0 || !(classA.types().get(0) instanceof TypeDeclaration)) {
            return ans;
        }

        MethodCallVisitor visitor = new MethodCallVisitor(ans);
        classA.accept(visitor);
        return visitor.getAns();
    }

    /**
     * 判断类A中是否有B类型的参数，并输出次数
     *
     * @param classA 类A对应的抽象语法树
     * @return 参数为B的个数
     */
    private List<String> getMethodParameters(CompilationUnit classA) {
        List<String> ans = new ArrayList<String>();
        // 获取TypeDeclaration

        for (Object obj : classA.types()) {
            if (obj instanceof TypeDeclaration) {
                TypeDeclaration typeA = (TypeDeclaration) obj;
                MethodDeclaration[] methods = typeA.getMethods();
                for (MethodDeclaration method : methods) {
                    if (method.parameters() != null) {
                        for (Object parameter : method.parameters()) {
                            if (parameter instanceof SingleVariableDeclaration) {
                                SingleVariableDeclaration var = (SingleVariableDeclaration) parameter;
                                if (var.getType().resolveBinding() != null) {
                                    ans.add(var.getType().resolveBinding().getQualifiedName());
                                } else {
                                    System.out.println("param binding is null");
                                }
                            }
                        }
                    }
                }
            }
        }
        return ans;
    }

    /**
     * 判断类A中是否有B类型的返回，并输出次数
     *
     * @param classA 类A对应的抽象语法树
     * @return 返回为B的个数
     */
    private List<String> getMethodReturns(CompilationUnit classA) {
        List<String> ans = new ArrayList<String>();
        // 获取TypeDeclaration

        for (Object obj : classA.types()) {
            if (obj instanceof TypeDeclaration) {
                TypeDeclaration typeA = (TypeDeclaration) obj;
                MethodDeclaration[] methods = typeA.getMethods();
                for (MethodDeclaration method : methods) {
                    if (method.getReturnType2() != null && method.getReturnType2().resolveBinding() != null) {
                        ans.add(method.getReturnType2().resolveBinding().getQualifiedName());
                    } else if (method.getReturnType2() != null && method.getReturnType2().resolveBinding() == null) {
                        System.out.println("return binding is null");
                    }
                }
            }
        }
        return ans;
    }

    private List<String> getMethodAnnotations(CompilationUnit classA) {
        List<String> ans = new ArrayList<String>();
        // 获取TypeDeclaration

        for (Object obj : classA.types()) {
            if (obj instanceof TypeDeclaration) {
                TypeDeclaration typeA = (TypeDeclaration) obj;
                MethodDeclaration[] methods = typeA.getMethods();
                for (MethodDeclaration method : methods) {
                    for (Object modifier : method.modifiers()) {
                        if (modifier instanceof NormalAnnotation) {
                            NormalAnnotation annotation = (NormalAnnotation) modifier;
                            org.eclipse.jdt.core.dom.ITypeBinding binding = annotation.resolveTypeBinding();
                            ans.add(binding.getQualifiedName());
                        }
                    }
                }
            }
        }

        return ans;
    }

    /**
     * 判断类A中是否有B类型的实例化，并输出次数
     *
     * @param classA 类A对应的抽象语法树
     * @return 返回为B的个数
     */
    private List<String> getInstances(CompilationUnit classA) {
        List<String> ans = new ArrayList<String>();
        // 获取TypeDeclaration
        if (classA.types().size() == 0 || !(classA.types().get(0) instanceof TypeDeclaration)) {
            return ans;
        }

        JavaInstanceVisitor visitor = new JavaInstanceVisitor(ans);
        classA.accept(visitor);
        return visitor.getAns();
    }

    /**
     * 判断类A中是否有B类型的变量声明，并输出次数
     *
     * @param classA 类A对应的抽象语法树
     * @return 变量为B的个数
     */
    private List<String> getVariables(CompilationUnit classA) {
        List<String> ans = new ArrayList<String>();
        // 获取TypeDeclaration
        if (classA.types().size() == 0 || !(classA.types().get(0) instanceof TypeDeclaration)) {
            return ans;
        }

        JavaVariableVisitor visitor = new JavaVariableVisitor(ans);
        classA.accept(visitor);
        return visitor.getAns();
    }

    /**
     * 判断类A中是否有B类型的引用，并输出次数
     *
     * @param classA 类A对应的抽象语法树
     * @return 返回引用B的个数
     */
    private List<String> getImportClasses(CompilationUnit classA) {
        List<String> ans = new ArrayList<String>();
        // 获取TypeDeclaration
        if (classA.types().size() == 0 || !(classA.types().get(0) instanceof TypeDeclaration)) {
            return ans;
        }

        for (Object obj : classA.imports()) {
            if (obj instanceof ImportDeclaration) {
                ImportDeclaration imp = (ImportDeclaration) obj;
                ans.add(imp.getName().getFullyQualifiedName());
            }
        }
        return ans;
    }


    /**
     * 重写visit方法，以便完全遍历语法树
     */
    private class JavaVariableVisitor extends ASTVisitor {
        private List<String> ans = new ArrayList<String>();

        public JavaVariableVisitor(List<String> ans) {
            this.ans = ans;
        }


        @Override
        public boolean visit(VariableDeclarationStatement node) {
            ITypeBinding binding = node.getType().resolveBinding();
            if (binding != null) {
                String className = binding.getQualifiedName();
                ans.add(className);
            } else {
                System.out.println("variable binding is null");
            }

            return super.visit(node);
        }

        public List<String> getAns() {
            return ans;
        }

    }


    private class MethodCallVisitor extends ASTVisitor {
        private List<String> ans = new ArrayList<String>();

        public MethodCallVisitor(List<String> ans) {
            this.ans = ans;
        }

        @Override
        public boolean visit(MethodInvocation node) {
            IMethodBinding binding = node.resolveMethodBinding();
            if (binding != null) {
                String className = binding.getDeclaringClass().getQualifiedName();
                ans.add(className);
            } else if (node.getExpression() != null) {
                Expression expression = node.getExpression();
                ITypeBinding typeBinding = expression.resolveTypeBinding();
                if (typeBinding != null) {
                    ans.add(typeBinding.getQualifiedName());
                } else {
//                    System.out.println("call binding is null");
                }
            } else {
//                System.out.println("call binding is null");
            }
            return true;
        }

        public List<String> getAns() {
            return ans;
        }
    }


    private class JavaInstanceVisitor extends ASTVisitor {
        private List<String> ans = new ArrayList<String>();


        public JavaInstanceVisitor(List<String> ans) {
            this.ans = ans;
        }


        @Override
        public boolean visit(ClassInstanceCreation node) {
            Type type = node.getType();
            if (type instanceof SimpleType) {
                SimpleType simpleType = (SimpleType) type;
                org.eclipse.jdt.core.dom.ITypeBinding binding = simpleType.resolveBinding();
                if (binding != null) {
                    String typeName = binding.getQualifiedName();
                    ans.add(typeName);
                } else {
                    System.out.println("instance binding is null");
                }

            }
            return true;
        }

        @Override
        public boolean visit(SuperConstructorInvocation node) {
            IMethodBinding binding = node.resolveConstructorBinding();
            if (binding != null) {
                String typeName = binding.getDeclaringClass().getQualifiedName();
                ans.add(typeName);
            } else {
                System.out.println("instance binding is null");
            }
            return true;
        }

        public List<String> getAns() {
            return ans;
        }

    }


    public IASTTranslationUnit generateASTFromC(File file) {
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
        FileContent fileContent = FileContent.create(file.getAbsolutePath(), src.toCharArray());
        IncludeFileContentProvider emptyIncludes = IncludeFileContentProvider.getEmptyFilesProvider();
        IScannerInfo scanInfo = new IScannerInfo() {
            @Override
            public HashMap<String, String> getDefinedSymbols() {
                return new HashMap<>();
            }

            @Override
            public String[] getIncludePaths() {
                return new String[0];
            }
        };
        IIndex index = null;
        int options = ILanguage.OPTION_IS_SOURCE_UNIT;
        IASTTranslationUnit translationUnit = null;
        try {
            translationUnit = GPPLanguage.getDefault().getASTTranslationUnit(fileContent, scanInfo, emptyIncludes, index, options, new DefaultLogService());
        } catch (CoreException e) {
            e.printStackTrace();
        }
        return translationUnit;
    }

    public void getEdgeForCPlus() {
        if (fileGraphGenerator.getFileGraph().getEdges() == null) {
            fileGraphGenerator.getFileGraph().setEdges(new ArrayList<FileEdge>());
        }
        fileEdgeList = fileGraphGenerator.getFileGraph().getEdges();
        nodeMap = fileGraphGenerator.getFileGraph().getNodes();
        List<IASTTranslationUnit> translationUnits = new ArrayList<>();
        Map<String, FileNode> astNodeMap = new HashMap<>();

        for (File file : fileGraphGenerator.getFileList()) {
            String path = file.getAbsolutePath();
            FileNode fileNode = nodeMap.get(path);
            IASTTranslationUnit translationUnit = generateASTFromC(file);
            translationUnits.add(translationUnit);

            astNodeMap.put(file.getName(), fileNode);

            IASTDeclaration[] declarations = translationUnit.getDeclarations();
            for (IASTDeclaration declaration : declarations) {
                if (declaration instanceof IASTSimpleDeclaration) {
                    IASTDeclSpecifier declSpecifier = ((IASTSimpleDeclaration) declaration).getDeclSpecifier();
                    if (declSpecifier instanceof CPPASTCompositeTypeSpecifier) {
                        CPPASTCompositeTypeSpecifier compositeTypeSpecifier = (CPPASTCompositeTypeSpecifier) declSpecifier;
                        String name = compositeTypeSpecifier.getName().toString();
                        astNodeMap.put(name, fileNode);
                    }
                }
            }

            FunctionDeclareVisitor functionDeclareVisitor = new FunctionDeclareVisitor();
            functionDeclareVisitor.shouldVisitDeclarations = true;
            translationUnit.accept(functionDeclareVisitor);
            List<String> functionList = functionDeclareVisitor.getFunctionList();
            for (String function : functionList) {
                astNodeMap.put(function, fileNode);
            }

        }
        int size = translationUnits.size();
        Map<Pair<FileNode, FileNode>, FileEdge> existEdge = new HashMap<Pair<FileNode, FileNode>, FileEdge>();
        for (int i = 0; i < size; i++) {
            IASTTranslationUnit translationUnit = translationUnits.get(i);
            FileNode fromNode = nodeMap.get(fileGraphGenerator.getFileList().get(i).getAbsolutePath());

            //判断继承关系
            List<String> superClasses = getSuperClasses(translationUnit);
            generateEdgeByType(superClasses, DependencyType.OtherAssociation, fromNode, astNodeMap, existEdge);

            //判断关联关系
            List<String> associations = getAssociations(translationUnit);
            generateEdgeByType(associations, DependencyType.OtherAssociation, fromNode, astNodeMap, existEdge);

            //判断函数调用关系
            List<String> methodCalls = getFunctionCalls(translationUnit);
            generateEdgeByType(methodCalls, DependencyType.Call, fromNode, astNodeMap, existEdge);

            //判断实例化关系
            List<String> instances = getInstances(translationUnit);
            generateEdgeByType(instances, DependencyType.Instantiation, fromNode, astNodeMap, existEdge);

            //判断参数耦合关系
            List<String> methodParameters = getFunctionParameters(translationUnit);
            generateEdgeByType(methodParameters, DependencyType.Parameter, fromNode, astNodeMap, existEdge);
            //判断返回耦合关系
            List<String> methodReturns = getFunctionReturns(translationUnit);
            generateEdgeByType(methodReturns, DependencyType.Return, fromNode, astNodeMap, existEdge);

            //判断变量声明耦合关系
            List<String> variables = getVariableDeclarations(translationUnit);
            generateEdgeByType(variables, DependencyType.DeclarationType, fromNode, astNodeMap, existEdge);

            //判断引用耦合关系
            List<String> importClasses = getIncludes(translationUnit);
            generateEdgeByType(importClasses, DependencyType.Import, fromNode, astNodeMap, existEdge);

            //判断定义声明耦合
            List<String> definitions = getFunctionDefinitions(translationUnit);
            generateEdgeByType(definitions, DependencyType.DeclarationType, fromNode, astNodeMap, existEdge);
        }

    }

    public List<String> getSuperClasses(IASTTranslationUnit tuA) {
        SuperClassVisitor visitor = new SuperClassVisitor();
        visitor.shouldVisitDeclarations = true;
        tuA.accept(visitor);
        return visitor.getAns();
    }

    private class SuperClassVisitor extends org.eclipse.cdt.core.dom.ast.ASTVisitor {
        List<String> ans;

        public SuperClassVisitor() {
            ans = new ArrayList<String>();
        }

        @Override
        public int visit(IASTDeclaration declaration) {
            if (declaration instanceof IASTSimpleDeclaration) {
                IASTSimpleDeclaration simpleDeclaration = (IASTSimpleDeclaration) declaration;
                IASTDeclSpecifier declSpecifier = simpleDeclaration.getDeclSpecifier();
                if (declSpecifier instanceof CPPASTCompositeTypeSpecifier) {
                    CPPASTCompositeTypeSpecifier compositeTypeSpecifier = (CPPASTCompositeTypeSpecifier) declSpecifier;
                    for (ICPPASTCompositeTypeSpecifier.ICPPASTBaseSpecifier IBaseSpecifier : compositeTypeSpecifier.getBaseSpecifiers()) {
                        if (IBaseSpecifier instanceof CPPASTBaseSpecifier) {
                            CPPASTBaseSpecifier baseSpecifier = (CPPASTBaseSpecifier) IBaseSpecifier;
                            String baseSpecifierName = baseSpecifier.getNameSpecifier().toString();
                            ans.add(baseSpecifierName);
                        }
                    }
                }
            }
            return PROCESS_CONTINUE;
        }

        public List<String> getAns() {
            return ans;
        }
    }

    public List<String> getAssociations(IASTTranslationUnit tuA) {
        FieldsAndGlobalVisitor visitor = new FieldsAndGlobalVisitor();
        visitor.shouldVisitDeclarations = true;
        tuA.accept(visitor);
        return visitor.getAns();
    }

    private class FieldsAndGlobalVisitor extends org.eclipse.cdt.core.dom.ast.ASTVisitor {
        List<String> ans;

        public FieldsAndGlobalVisitor() {
            ans = new ArrayList<String>();
        }

        public int visit(IASTDeclaration declaration) {
            if (declaration instanceof IASTSimpleDeclaration) {
                IASTSimpleDeclaration simpleDeclaration = (IASTSimpleDeclaration) declaration;
                IASTDeclSpecifier declSpecifier = simpleDeclaration.getDeclSpecifier();
                if (declSpecifier instanceof IASTNamedTypeSpecifier) {
                    IASTNamedTypeSpecifier namedTypeSpecifier = (IASTNamedTypeSpecifier) declSpecifier;
                    if (simpleDeclaration.getDeclarators().length != 0) {
                        IASTDeclarator declarator = simpleDeclaration.getDeclarators()[0];
                        if (declarator instanceof ICPPASTDeclarator) {
                            ICPPASTDeclarator cppDeclarator = (ICPPASTDeclarator) declarator;
                            org.eclipse.cdt.core.dom.ast.IBinding binding = cppDeclarator.getName().resolveBinding();
                            if (binding instanceof IVariable) {
                                IVariable variable = (IVariable) binding;
                                try {
                                    if (!(variable instanceof IField) && !(variable instanceof CPPVariable && ((CPPVariable) variable).isGloballyQualified())) {
                                        return PROCESS_CONTINUE;
                                    }
                                } catch (DOMException e) {
                                    e.printStackTrace();
                                }
                                ans.add(namedTypeSpecifier.getName().toString());
                            }
                        }
                    }
                }
            }
            return PROCESS_CONTINUE;
        }

        public List<String> getAns() {
            return ans;
        }
    }

    public List<String> getFunctionCalls(IASTTranslationUnit tuA) {
        FunctionCallVisitor visitor = new FunctionCallVisitor();
        visitor.shouldVisitExpressions = true;
        tuA.accept(visitor);
        return visitor.getAns();
    }

    private class FunctionCallVisitor extends org.eclipse.cdt.core.dom.ast.ASTVisitor {
        List<String> ans;

        public FunctionCallVisitor() {
            ans = new ArrayList<String>();
        }

        @Override
        public int visit(IASTExpression expression) {
            if (expression instanceof IASTFunctionCallExpression) {
                IASTFunctionCallExpression functionCall = (IASTFunctionCallExpression) expression;
                IASTExpression functionNameExp = functionCall.getFunctionNameExpression();
                if (functionNameExp instanceof IASTFieldReference) {
                    IASTName name = ((IASTFieldReference) functionNameExp).getFieldName();
                    ans.add(name.toString());
                } else if (functionNameExp instanceof IASTIdExpression) {
                    IASTName name = ((IASTIdExpression) functionNameExp).getName();
                    ans.add(name.toString());
                }
            }
            return PROCESS_CONTINUE;
        }

        public List<String> getAns() {
            return ans;
        }
    }

    private class FunctionDeclareVisitor extends org.eclipse.cdt.core.dom.ast.ASTVisitor {
        private List<String> functionList;

        public FunctionDeclareVisitor() {
            functionList = new ArrayList<String>();
        }

        @Override
        public int visit(IASTDeclaration declaration) {
            if (declaration instanceof IASTSimpleDeclaration) {
                if (((IASTSimpleDeclaration) declaration).getDeclarators().length != 0) {
                    IASTDeclarator declarator = ((IASTSimpleDeclaration) declaration).getDeclarators()[0];
                    if (declarator instanceof IASTFunctionDeclarator) {
                        String parent = null;
                        if (declaration.getParent() instanceof IASTCompositeTypeSpecifier) {
                            IASTCompositeTypeSpecifier specifier = (IASTCompositeTypeSpecifier) declaration.getParent();
                            parent = specifier.getName().toString();
                        }
                        IASTFunctionDeclarator functionDeclarator = (IASTFunctionDeclarator) declarator;
                        IASTName functionName = functionDeclarator.getName();
                        String fullName = parent == null ? functionName.toString() : parent + "::" + functionName.toString();
                        functionList.add(fullName);
                        functionList.add(functionName.toString());
                    }
                }
            }
            return PROCESS_CONTINUE;
        }

        public List<String> getFunctionList() {
            return functionList;
        }
    }

    public List<String> getInstances(IASTTranslationUnit tuA) {
        CInstanceVisitor visitor = new CInstanceVisitor();
        visitor.shouldVisitExpressions = true;
        tuA.accept(visitor);
        return visitor.getAns();
    }

    private class CInstanceVisitor extends org.eclipse.cdt.core.dom.ast.ASTVisitor {
        List<String> ans;

        public CInstanceVisitor() {
            ans = new ArrayList<String>();
        }

        public int visit(IASTExpression expression) {
            if (expression instanceof ICPPASTNewExpression) {
                ICPPASTNewExpression newExpression = (ICPPASTNewExpression) expression;
                IASTDeclSpecifier specifier = newExpression.getTypeId().getDeclSpecifier();
                if (specifier instanceof IASTNamedTypeSpecifier) {
                    IASTNamedTypeSpecifier namedTypeSpecifier = (IASTNamedTypeSpecifier) specifier;
                    IASTName name = namedTypeSpecifier.getName();
                    ans.add(name.toString());
                }
            }

            return PROCESS_CONTINUE;
        }

        public List<String> getAns() {
            return ans;
        }
    }

    public List<String> getFunctionParameters(IASTTranslationUnit tuA) {
        FunctionParameterVisitor visitor = new FunctionParameterVisitor();
        visitor.shouldVisitDeclarators = true;
        tuA.accept(visitor);
        return visitor.getAns();
    }

    private class FunctionParameterVisitor extends org.eclipse.cdt.core.dom.ast.ASTVisitor {
        List<String> ans;

        public FunctionParameterVisitor() {
            ans = new ArrayList<String>();
        }

        @Override
        public int visit(IASTDeclarator declarator) {
            if (declarator instanceof ICPPASTFunctionDeclarator) {
                ICPPASTFunctionDeclarator functionDeclarator = (ICPPASTFunctionDeclarator) declarator;
                IASTParameterDeclaration[] parameters = functionDeclarator.getParameters();
                for (IASTParameterDeclaration parameter : parameters) {
                    IASTDeclSpecifier declSpecifier = parameter.getDeclSpecifier();
                    if (declSpecifier instanceof IASTNamedTypeSpecifier) {
                        IASTNamedTypeSpecifier namedTypeSpecifier = (IASTNamedTypeSpecifier) declSpecifier;
                        IASTName name = namedTypeSpecifier.getName();
                        ans.add(name.toString());
                    } else if (declSpecifier instanceof IASTElaboratedTypeSpecifier) {
                        IASTElaboratedTypeSpecifier namedTypeSpecifier = (IASTElaboratedTypeSpecifier) declSpecifier;
                        IASTName name = namedTypeSpecifier.getName();
                        ans.add(name.toString());
                    }
                }
            }
            return PROCESS_CONTINUE;
        }

        public List<String> getAns() {
            return ans;
        }
    }

    public List<String> getFunctionReturns(IASTTranslationUnit tuA) {
        FunctionReturnVisitor visitor = new FunctionReturnVisitor();
        visitor.shouldVisitDeclarations = true;
        tuA.accept(visitor);
        return visitor.getAns();
    }

    private class FunctionReturnVisitor extends org.eclipse.cdt.core.dom.ast.ASTVisitor {
        List<String> ans;

        public FunctionReturnVisitor() {
            ans = new ArrayList<String>();
        }

        @Override
        public int visit(IASTDeclaration declaration) {
            if (declaration instanceof IASTFunctionDefinition) {
                IASTFunctionDefinition functionDefinition = (IASTFunctionDefinition) declaration;
                IASTDeclSpecifier declSpecifier = functionDefinition.getDeclSpecifier();
                if (declSpecifier instanceof ICPPASTNamedTypeSpecifier) {
                    ICPPASTNamedTypeSpecifier namedTypeSpecifier = (ICPPASTNamedTypeSpecifier) declSpecifier;
                    IASTName name = namedTypeSpecifier.getName();
                    ans.add(name.toString());
                } else if (declSpecifier instanceof IASTElaboratedTypeSpecifier) {
                    IASTElaboratedTypeSpecifier namedTypeSpecifier = (IASTElaboratedTypeSpecifier) declSpecifier;
                    IASTName name = namedTypeSpecifier.getName();
                    ans.add(name.toString());
                }
            }
            return PROCESS_CONTINUE;
        }

        public List<String> getAns() {
            return ans;
        }
    }

    public List<String> getVariableDeclarations(IASTTranslationUnit tuA) {
        CVariableVisitor visitor = new CVariableVisitor();
        visitor.shouldVisitDeclarations = true;
        tuA.accept(visitor);
        return visitor.getAns();
    }

    private class CVariableVisitor extends org.eclipse.cdt.core.dom.ast.ASTVisitor {


        List<String> ans;

        public CVariableVisitor() {

            ans = new ArrayList<String>();
        }

        @Override
        public int visit(IASTDeclaration declaration) {
            if (declaration instanceof IASTSimpleDeclaration) {
                IASTSimpleDeclaration simpleDeclaration = (IASTSimpleDeclaration) declaration;
                IASTDeclSpecifier declSpecifier = simpleDeclaration.getDeclSpecifier();
                if (declSpecifier instanceof IASTNamedTypeSpecifier) {
                    IASTNamedTypeSpecifier namedTypeSpecifier = (IASTNamedTypeSpecifier) declSpecifier;
                    if (simpleDeclaration.getDeclarators().length != 0) {
                        IASTDeclarator declarator = simpleDeclaration.getDeclarators()[0];
                        if (declarator instanceof ICPPASTDeclarator) {
                            ICPPASTDeclarator cppDeclarator = (ICPPASTDeclarator) declarator;
                            IBinding binding = cppDeclarator.getName().resolveBinding();
                            if (binding instanceof IVariable) {
                                IVariable variable = (IVariable) binding;
                                try {
                                    if ((variable instanceof IField) || (variable instanceof CPPVariable && ((CPPVariable) variable).isGloballyQualified())) {
                                        return PROCESS_CONTINUE;
                                    }
                                } catch (DOMException e) {
                                    e.printStackTrace();
                                }
                                ans.add(namedTypeSpecifier.getName().toString());
                            }
                        }
                    }
                }
            }
            return PROCESS_CONTINUE;
        }

        public List<String> getAns() {
            return ans;
        }
    }


    public List<String> getIncludes(IASTTranslationUnit tuA) {
        IncludeDirectiveVisitor visitor = new IncludeDirectiveVisitor();
        visitor.shouldVisitTranslationUnit = true;
        tuA.accept(visitor);
        return visitor.getAns();
    }

    private class IncludeDirectiveVisitor extends org.eclipse.cdt.core.dom.ast.ASTVisitor {
        List<String> ans;

        public IncludeDirectiveVisitor() {
            ans = new ArrayList<String>();
        }

        @Override
        public int visit(IASTTranslationUnit tuA) {
            IASTPreprocessorIncludeStatement[] includeStatements = tuA.getIncludeDirectives();

            for (IASTPreprocessorIncludeStatement includeStatement : includeStatements) {
                String includeName = includeStatement.getName().toString();
                ans.add(includeName);
            }
            return PROCESS_CONTINUE;
        }

        public List<String> getAns() {
            return ans;
        }
    }

    public List<String> getFunctionDefinitions(IASTTranslationUnit tuA) {
        FunctionDefinitionVisitor visitor = new FunctionDefinitionVisitor();
        visitor.shouldVisitDeclarations = true;
        tuA.accept(visitor);
        return visitor.getAns();
    }

    private class FunctionDefinitionVisitor extends org.eclipse.cdt.core.dom.ast.ASTVisitor {
        List<String> ans;

        public FunctionDefinitionVisitor() {
            ans = new ArrayList<String>();
        }

        @Override
        public int visit(IASTDeclaration declaration) {
            if (declaration instanceof IASTFunctionDefinition) {
                IASTFunctionDefinition definition = (IASTFunctionDefinition) declaration;
                IASTDeclarator declarator = definition.getDeclarator();
                IASTName name = declarator.getName();
                ans.add(name.toString());
            }
            return PROCESS_CONTINUE;
        }

        public List<String> getAns() {
            return ans;
        }
    }
}
