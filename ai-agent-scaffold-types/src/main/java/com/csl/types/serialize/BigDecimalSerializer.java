package com.csl.types.serialize;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * BigDecimal 序列化器
 */
public class BigDecimalSerializer extends JsonSerializer {
    public static final BigDecimalSerializer instance = new BigDecimalSerializer();

    @Override
    public void serialize(Object o, JsonGenerator jsonGenerator, SerializerProvider serializerProvider) throws IOException {
        if (o instanceof BigDecimal bigDecimal) {
            // 保留两位小数，四舍五入
            jsonGenerator.writeString(bigDecimal.setScale(2, RoundingMode.HALF_UP).toString());
        }
    }
}
