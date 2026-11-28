package com.codigosintetico.llmport.llm.infrastructure.adapters.mcp;

import com.codigosintetico.llmport.llm.application.ports.out.ToolExecutionPort;
import com.codigosintetico.llmport.llm.domain.model.ToolCall;
import java.util.Map;
import java.util.function.Function;

public final class McpToolExecutionAdapter implements ToolExecutionPort {

    private final Map<String, Function<Map<String, Object>, String>> tools;

    public McpToolExecutionAdapter(Map<String, Function<Map<String, Object>, String>> tools) {
        this.tools = tools == null ? Map.of() : Map.copyOf(tools);
    }

    @Override
    public String executeTool(ToolCall call) {
        Function<Map<String, Object>, String> handler = tools.get(call.name());
        if (handler == null) {
            return "MCP_TOOL_NOT_FOUND: " + call.name();
        }
        return handler.apply(call.arguments());
    }
}
