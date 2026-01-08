package com.dvc.UrlManager.config;

import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.*;

@Configuration
public class ProjectConfig {

    @Autowired
    private DiscoveryClient discoveryClient;
    @Bean
    public static JedisPool getRedisInstance(){
        GenericObjectPoolConfig<Jedis> config = new GenericObjectPoolConfig<>();
        config.setMaxTotal(200);
        config.setMaxIdle(50);
        config.setMinIdle(10);
        config.setBlockWhenExhausted(true);
        config.setMaxWait(Duration.ofSeconds(30));
        return new JedisPool(config,System.getenv().getOrDefault("REDIS_HOST", "localhost"), 6379);
    }

    @Bean
    public String printAllServices() {
        List<String> services = discoveryClient.getServices();
        System.out.println("Services registered: " + services);
        for (String serviceId : services) {
            List<ServiceInstance> instances =
                    discoveryClient.getInstances(serviceId);

            System.out.println("Service: " + serviceId);
            for (ServiceInstance instance : instances) {
                System.out.println("  InstanceId : " + instance.getInstanceId());
                System.out.println("  Host       : " + instance.getHost());
                System.out.println("  Port       : " + instance.getPort());
                System.out.println("  URI        : " + instance.getUri());
                System.out.println("  Metadata   : " + instance.getMetadata());
            }
        }
        return "";
    }

    @Bean
    public ExecutorService executorService() {
        return Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
    }


}
