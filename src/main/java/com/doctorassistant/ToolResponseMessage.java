package com.doctorassistant;

import com.genaipeople.openai.Role;
import com.genaipeople.openai.message.Message;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ToolResponseMessage extends Message {
    @JsonProperty("tool_call_id")
    private String toolCallId;

    public ToolResponseMessage(String content, String functionName, String toolCallId) {
        super(content, Role.tool);
        setName(functionName);
        this.toolCallId = toolCallId;
    }

    @JsonProperty("tool_call_id")
    public String getToolCallId() {
        return toolCallId;
    }

    public void setToolCallId(String toolCallId) {
        this.toolCallId = toolCallId;
    }

    // *** CRITICAL: Prevent accidental serialization of tool_calls ***
    @Override
    public java.util.List<com.genaipeople.openai.response.ToolCall> getToolCalls() {
        return null;
    }
}
