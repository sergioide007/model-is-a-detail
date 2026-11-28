package com.codigosintetico.llmport.llm.application.ports.out;

import com.codigosintetico.llmport.llm.domain.model.ToolCall;

public interface ToolExecutionPort {

    String executeTool(ToolCall call);
}
