package com.hearthandcrown.core;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class ClientImportGuardGameTests {

    @GameTest(template = "test_floor")
    public static void noUnapprovedClientImportsInCommonCode(GameTestHelper helper) {
        Path javaRoot = Path.of("..", "src", "main", "java");
        Path allowlistPath = Path.of("..", "tools", "client_import_allowlist.txt");
        if (!Files.isDirectory(javaRoot) || !Files.isRegularFile(allowlistPath)) {
            helper.succeed();
            return;
        }
        try {
            Set<String> allowlist = Files.readAllLines(allowlistPath).stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty() && !s.startsWith("#"))
                    .collect(java.util.stream.Collectors.toSet());

            for (String entry : allowlist) {
                helper.assertTrue(Files.isRegularFile(javaRoot.resolve(entry)),
                        "Stale allowlist entry: " + entry);
            }

            List<String> violations;
            try (Stream<Path> walk = Files.walk(javaRoot)) {
                violations = walk.filter(Files::isRegularFile)
                        .filter(p -> p.toString().endsWith(".java"))
                        .filter(p -> {
                            String rel = javaRoot.relativize(p).toString().replace('\\', '/');
                            String[] parts = rel.split("/");
                            boolean inClientPkg = false;
                            for (int i = 0; i < parts.length - 1; i++) {
                                if ("client".equals(parts[i])) {
                                    inClientPkg = true;
                                    break;
                                }
                            }
                            return !inClientPkg && !allowlist.contains(rel);
                        })
                        .filter(p -> hasClientImport(p))
                        .map(p -> javaRoot.relativize(p).toString().replace('\\', '/'))
                        .toList();
            }
            helper.assertTrue(violations.isEmpty(),
                    "Common code imports client classes: " + String.join(", ", violations));
        } catch (IOException e) {
            helper.fail("Failed to scan client imports: " + e.getMessage());
        }
        helper.succeed();
    }

    private static boolean hasClientImport(Path file) {
        try {
            for (String line : Files.readAllLines(file)) {
                String t = line.trim();
                if (t.startsWith("import ") && (t.contains("net.minecraft.client.")
                        || t.contains("com.mojang.blaze3d."))) {
                    return true;
                }
            }
        } catch (IOException ignored) {
        }
        return false;
    }
}
