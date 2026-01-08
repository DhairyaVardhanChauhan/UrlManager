package com.dvc.UrlManager.service;

import com.dvc.UrlManager.client.CrawlerClient;
import com.dvc.UrlManager.dto.CrawlTask;
import com.dvc.UrlManager.dto.RobotsRules;
import com.dvc.UrlManager.utils.RobotHelper;
import com.dvc.UrlManager.utils.UrlHelper;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;

import java.util.List;

import static com.dvc.UrlManager.utils.UrlHelper.acquireDomainLock;
import static com.dvc.UrlManager.utils.UrlHelper.isDuplicateContent;

@Service
public class UrlService{
    private static final List<String> SEED_URLS = List.of(
            "https://www.scrapingcourse.com/ecommerce"
    );

    private final JedisPool jedisPool;
    private final CrawlerClient crawlerClient;
    public UrlService(JedisPool jedisPool,CrawlerClient crawlerClient) {
        this.jedisPool = jedisPool;
        this.crawlerClient = crawlerClient;
    }


    public CrawlTask getNextUrl() {
        while (true) {
            try (Jedis jedis = jedisPool.getResource()) {
                if (jedis.llen("queue") == 0 && jedis.llen("queue:retry") == 0) {
                    if (jedis.setnx("crawler:seeded", "1") == 1) {
                        for (String seed : SEED_URLS) {
                            jedis.rpush("queue", seed);
                        }
                        System.out.println("🌱 Seed URLs pushed");
                    }
                }
                List<String> data = jedis.blpop(0, "queue", "queue:retry");
                if (data == null) {
                    continue;
                }
                String rawUrl = data.get(1);
                String url;
                try {
                    url = UrlHelper.normalizeUrl(rawUrl);
                } catch (Exception e) {
                    continue;
                }
                jedis.lpush("queue:processing", url);
                try{
                    if (!UrlHelper.isValidData(url)) {
                        jedis.lrem("queue:processing", 1, url);
                        continue;
                    }
                }
                catch (Exception e){
                    jedis.lrem("queue:processing", 1, url);
                }
                String domain;
                try {
                    domain = UrlHelper.getDomain(url);
                } catch (Exception e) {
                    jedis.lrem("queue:processing", 1, url);
                    continue;
                }

                RobotsRules rules = RobotHelper.getRobotsRules(domain,jedis);

                String activeKey = "domain:active:" + domain;

                if (!RobotHelper.isAllowedByRobots(url, rules)) {
                    System.out.println("Blocked by robots.txt: " + url);
                    jedis.decr(activeKey);
                    jedis.lrem("queue:processing", 1, url);
                    continue;
                }
                if (!acquireDomainLock(domain, rules.crawlDelayMs,jedis)) {
                    jedis.decr(activeKey);
                    jedis.lrem("queue:processing", 1, url);
                    jedis.rpush("queue", url);
                    continue;
                }

                long active = jedis.incr(activeKey);

                if (active > 3) {
                    jedis.decr(activeKey);
                    jedis.lrem("queue:processing", 1, url);
                    jedis.rpush("queue", url);
                    continue;
                }
                if (jedis.sadd("visitedUrls", url) == 0) {
                    jedis.decr(activeKey);
                    jedis.lrem("queue:processing", 1, url);
                    continue;
                }
                Document doc;
                try {
                    doc = Jsoup.connect(url).get();
                } catch (Exception e) {
                    jedis.lrem("queue:processing", 1, url);
                    jedis.rpush("queue", url);
                    continue;
                }
                if (isDuplicateContent(doc.html(),jedis)) {
                    jedis.decr(activeKey);
                    jedis.lrem("queue:processing", 1, url);
                    jedis.hdel("url:retries", url);
                    continue;
                }
                boolean sent = false;
                try{
                    CrawlTask task = new CrawlTask(domain,url);
                    System.out.println("Sending task: " + task.toString());
                    ResponseEntity<Void> res = crawlerClient.crawl(task);
                    if (res.getStatusCode().is2xxSuccessful()) {
                        sent = true;
                    }
                }catch (Exception ignored){}
                if(!sent){
                    System.out.println("============================ [ERROR: BLOCKED DUE TO RATE LIMIT] ============================");
                    jedis.decr(activeKey);
                    jedis.lrem("queue:processing", 1, url);
                    jedis.rpush("queue:retry", url);
                }
            }
        }
    }

}
