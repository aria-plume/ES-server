package com.ariaplume.es.rule.check.dto;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

// 判定控制只接收 JSON 整数，禁止把小数或字符串静默转换成有效点数/授权。
public final class CheckIntegerDeserializer {
    private CheckIntegerDeserializer() { }
    private static int integer(JsonParser parser,int min,int max) {
        if(parser.currentToken()!=JsonToken.VALUE_NUMBER_INT)throw new BusinessException(ErrorCode.PARAM_INVALID,"骰点与授权轮次必须是JSON整数");
        int value=parser.getIntValue();if(value<min || value>max)throw new BusinessException(ErrorCode.PARAM_INVALID,"骰点或授权轮次超出允许范围");return value;
    }
    public static final class Dice extends ValueDeserializer<Integer> {
        @Override public Integer deserialize(JsonParser parser,DeserializationContext context){return integer(parser,1,6);}
    }
    public static final class Authorization extends ValueDeserializer<Integer> {
        @Override public Integer deserialize(JsonParser parser,DeserializationContext context){return integer(parser,0,2);}
    }
}
