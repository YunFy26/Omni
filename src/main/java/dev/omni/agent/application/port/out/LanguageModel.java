package dev.omni.agent.application.port.out;

public interface LanguageModel {

    ModelResponse complete(ModelRequest request);
}
