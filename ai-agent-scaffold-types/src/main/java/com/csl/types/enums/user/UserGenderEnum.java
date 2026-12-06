package com.csl.types.enums.user;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import com.csl.types.common.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 用户性别枚举
 */
@Getter
@RequiredArgsConstructor
public enum UserGenderEnum implements BaseEnum<Integer> {

    FEMALE("女", 0),
    MALE("男", 1),
    UNKNOWN("未知", 2);

    @JsonValue // 返回json时使用
    private final String label;
    @EnumValue
    private final Integer value;
}
