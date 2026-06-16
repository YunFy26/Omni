package dev.omni.agent.infrastructure.tool;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.omni.agent.domain.model.ToolCall;
import dev.omni.agent.infrastructure.tool.builtin.EchoTool;
import org.junit.jupiter.api.Test;

class SpringToolCatalogTest {

    private final SpringToolCatalog catalog = new SpringToolCatalog(
            List.of(new EchoTool()),
            new ObjectMapper()
    );

    @Test
    void turnsUnknownToolsIntoModelVisibleResults() {
        var result = catalog.execute(new ToolCall("call-1", "missing", "{}"));

        assertThat(result.error()).isTrue();
        assertThat(result.output()).contains("工具不存在");
    }

    @Test
    void turnsInvalidArgumentsIntoModelVisibleResults() {
        var result = catalog.execute(new ToolCall("call-1", "echo", "not-json"));

        assertThat(result.error()).isTrue();
        assertThat(result.output()).contains("工具执行失败");
    }
}
