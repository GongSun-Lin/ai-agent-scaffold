package com.csl.test.app;

import com.csl.domain.agent.model.entity.ChatCommandEntity;
import com.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import com.csl.domain.agent.service.IChatService;
import com.csl.types.utils.GsonUtils;
import com.google.adk.events.Event;
import com.google.adk.runner.Runner;
import com.google.adk.sessions.Session;
import com.google.genai.types.Content;
import com.google.genai.types.Part;
import io.reactivex.rxjava3.core.Flowable;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * @Author 陈世流
 * @Date 2026/8/18 21:02
 * @Description:
 */
@Slf4j
@SpringBootTest
public class AiAgentAutoConfigTest {

    @Resource
    private ApplicationContext applicationContext;
    @Resource
    private IChatService chatService;

    @Test
    public void test_agent() throws InterruptedException {
        AiAgentRegisterVO aiAgentRegisterVO = applicationContext.getBean("100001", AiAgentRegisterVO.class);

        String appName = aiAgentRegisterVO.getAppName();
        Runner runner = aiAgentRegisterVO.getRunner();

        Session session = runner.sessionService()
                .createSession(appName, "csl123")
                .blockingGet();
        Content userMsg = Content.fromParts(Part.fromText("查询一下佛山南海大学城明天的天气怎么样"));

        Flowable<Event> flowable = runner.runAsync("csl123", session.id(), userMsg);

        List<String> outputs = new ArrayList<>();
        flowable.blockingForEach(event -> outputs.add(event.stringifyContent()));

        log.info("outputs: {}", GsonUtils.toJson(outputs));

        new CountDownLatch(1).await();

    }

    @Test
    public void test_agent03() throws InterruptedException {
//        AiAgentRegisterVO aiAgentRegisterVO = applicationContext.getBean("100003", AiAgentRegisterVO.class);

//        String appName = aiAgentRegisterVO.getAppName();
//        Runner runner = aiAgentRegisterVO.getRunner();

//        Session session = runner.sessionService()
//                .createSession(appName, "csl123")
//                .blockingGet();
//        Content userMsg = Content.fromParts(Part.fromText("请你计算一下1+1等于多少？"));

//        Flowable<Event> flowable = runner.runAsync("csl123", session.id(), userMsg);
        String session1 = chatService.createSession("100003", "csl123");
        ChatCommandEntity chatCommandEntity = ChatCommandEntity.buildChatCommand("100003", "csl123", "请你搜索一下鱼皮程序员的信息", null, null);
        chatCommandEntity.setSessionId(session1);
        List<String> strings = chatService.handleMessage(chatCommandEntity);
//        List<String> outputs = new ArrayList<>();
//        flowable.blockingForEach(event -> outputs.add(event.stringifyContent()));

        log.info("outputs: {}", GsonUtils.toJson(strings));

        new CountDownLatch(1).await();

    }

    @Test
    public void test_agent02() throws InterruptedException {
        AiAgentRegisterVO aiAgentRegisterVO = applicationContext.getBean("100002", AiAgentRegisterVO.class);

        String appName = aiAgentRegisterVO.getAppName();
        Runner runner = aiAgentRegisterVO.getRunner();

        Session session = runner.sessionService()
                .createSession(appName, "csl123")
                .blockingGet();
        Content userMsg = Content.fromParts(Part.fromText("你有什么能力？"));

        Flowable<Event> flowable = runner.runAsync("csl123", session.id(), userMsg);

        List<String> outputs = new ArrayList<>();
        flowable.blockingForEach(event-> outputs.add(event.stringifyContent()));

        log.info("outputs: {}", outputs);

    }
}
