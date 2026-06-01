package com.zzh.xiaohashu.comment.biz.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zzh.xiaohashu.comment.biz.domain.dataobject.MqSendFailDO;
import com.zzh.xiaohashu.comment.biz.domain.mapper.MqSendFailDOMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * MQ 发送失败重试定时任务
 * 定时扫表，将发送失败的 MQ 再次发送，成功后物理删除记录
 *
 * @author zzh
 * @since 2026-05-31
 */
@Component
@Slf4j
public class MqRetryJob {

    @Resource
    private MqSendFailDOMapper mqSendFailDOMapper;
    @Resource
    private RocketMQTemplate rocketMQTemplate;

    /**
     * 每 60 秒扫描一次失败记录表，重试发送
     */
    @Scheduled(fixedDelay = 60000)
    public void retrySendMq() {
        log.info("==> 开始执行 MQ 发送失败重试定时任务");

        // 每次最多处理 100 条
        List<MqSendFailDO> failList = mqSendFailDOMapper.selectList(
                new LambdaQueryWrapper<MqSendFailDO>()
                        .orderByAsc(MqSendFailDO::getId)
                        .last("LIMIT 100")
        );

        if (failList == null || failList.isEmpty()) {
            log.info("==> 无待重试的 MQ 发送失败记录");
            return;
        }

        log.info("==> 本次扫描到 {} 条待重试记录", failList.size());

        for (MqSendFailDO record : failList) {
            try {
                // 同步发送 MQ
                rocketMQTemplate.syncSend(record.getTopic(),
                        MessageBuilder.withPayload(record.getBodyJson()).build());
                // 发送成功，物理删除该记录
                mqSendFailDOMapper.deleteById(record.getId());
                log.info("==> MQ 重试发送成功并删除记录, id: {}, Topic: {}", record.getId(), record.getTopic());
            } catch (Exception e) {
                log.error("==> MQ 重试发送失败, id: {}, Topic: {}, 等待下次重试", record.getId(), record.getTopic(), e);
            }
        }

        log.info("==> MQ 发送失败重试定时任务执行完毕");
    }
}
