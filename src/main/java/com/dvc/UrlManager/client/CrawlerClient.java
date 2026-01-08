package com.dvc.UrlManager.client;

import com.dvc.UrlManager.dto.CrawlTask;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "webcrawler",
        path="/crawl"
)
public interface CrawlerClient {

    @PostMapping
    ResponseEntity<Void> crawl(@RequestBody CrawlTask task);
}
