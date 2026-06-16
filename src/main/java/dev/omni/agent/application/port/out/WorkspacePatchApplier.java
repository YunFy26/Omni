package dev.omni.agent.application.port.out;

public interface WorkspacePatchApplier {

    String apply(String targetPath, String unifiedDiff);
}
