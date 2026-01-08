package com.dvc.UrlManager.config;

import com.dvc.UrlManager.service.UrlService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;

@Component
public class ApplicationStarter implements ApplicationRunner {

    private final UrlService urlService;
    private final ExecutorService executorService;

    public ApplicationStarter(UrlService urlService, ExecutorService executorService) {
        this.urlService = urlService;
        this.executorService = executorService;
    }

    @Override
    public void run(ApplicationArguments args) {
        for(int i = 0;i<Runtime.getRuntime().availableProcessors();i++){
            executorService.submit(()->{
                urlService.getNextUrl();
            });
        }
    }
}

