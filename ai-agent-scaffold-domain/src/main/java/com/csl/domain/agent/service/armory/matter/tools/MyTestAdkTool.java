package com.csl.domain.agent.service.armory.matter.tools;

import com.google.adk.tools.Annotations;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * @Author 陈世流
 * @Date 2026/12/7 11:51
 * @Description: 谷歌 ADK 测试工具
 */
@Service("myTestAdkTool")
@Slf4j
public class MyTestAdkTool {

    @Annotations.Schema(name = "multiply", description = "两个数相乘工具")
    public int multiply(@Annotations.Schema(name = "num1", description = "第一个数") int num1, @Annotations.Schema(name = "num2", description = "第二个数") int num2) {
        return num1 * num2;
    }

    @Annotations.Schema(name = "divide", description = "两个数相除工具")
    public int divide(@Annotations.Schema(name = "num1", description = "第一个数") int num1, @Annotations.Schema(name = "num2", description = "第二个数") int num2) {
        return num1 / num2;
    }

    @Annotations.Schema(name = "subtract", description = "两个数相减工具")
    public int subtract(@Annotations.Schema(name = "numberObj", description = "数字接收实体") NumberObj numberObj) {
        return numberObj.getNum1() - numberObj.getNum2();
    }
}
