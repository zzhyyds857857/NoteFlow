import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.common.message.Message;

/**
 * 直接向 LikeUnlikeTopic 发送消息，用于验证「同一条消息被重复消费」的幂等性。
 * 用法：Sender "<json body>" <重复次数>
 */
public class Sender {
    public static void main(String[] a) throws Exception {
        String body = a[0];
        int n = Integer.parseInt(a[1]);
        DefaultMQProducer p = new DefaultMQProducer("like_idempotent_test_producer");
        p.setNamesrvAddr("192.168.100.128:9876");
        p.start();
        for (int i = 0; i < n; i++) {
            Message m = new Message("LikeUnlikeTopic", "Like", body.getBytes("UTF-8"));
            p.send(m);
        }
        p.shutdown();
        System.out.println("已发送 " + n + " 条相同消息");
    }
}
