package com.dvc.UrlManager.dto;

public class CrawlTask {
    private String domain;
    private String url;

    public CrawlTask(String domain, String url) {
        this.domain = domain;
        this.url = url;
    }

    public String getDomain() {
        return domain;
    }

    public void setDomain(String domain) {
        this.domain = domain;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    @Override
    public String toString() {
        return "CrawlTask{" +
                "domain='" + domain + '\'' +
                ", url='" + url + '\'' +
                '}';
    }
}

