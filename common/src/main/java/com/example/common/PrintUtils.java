package com.example.common;

/**
 * 通用工具类 - 打印带边框的分隔标题，方便对比输出
 */
public class PrintUtils {

    public static void printSection(String title) {
        int width = 60;
        String line = "=".repeat(width);
        System.out.println("\n" + line);
        System.out.printf("  %s%n", title);
        System.out.println(line);
    }

    public static void printStep(int step, String description) {
        System.out.printf("\n[Step %d] %s%n", step, description);
        System.out.println("-".repeat(50));
    }

    public static void printResult(String label, String result) {
        System.out.printf("  >> %s: %s%n", label, result);
    }

    public static void printCompare(String framework, String content) {
        System.out.printf("\n【%s】%n%s%n", framework, content);
    }
}
