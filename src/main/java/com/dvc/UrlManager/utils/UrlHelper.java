package com.dvc.UrlManager.utils;

import com.google.common.hash.Hashing;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.params.SetParams;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;

@Service
public class UrlHelper {

    private static JedisPool jedisPool;

    public UrlHelper(JedisPool pool) {
        UrlHelper.jedisPool = pool;
    }

    public static Jedis getJedis() {
        return jedisPool.getResource();
    }

    public static Document retrieveHTML(String url) throws IOException {

        Document document = Jsoup.connect(url).get();
//        System.out.println(document.html());
        return document;

    }

    public static String normalizeUrl(String url) throws URISyntaxException {
        URI uri = new URI(url).normalize();
        String scheme = uri.getScheme();
        if (scheme == null) {
            throw new URISyntaxException(url, "Missing scheme");
        }
        scheme = scheme.toLowerCase();
        String host = uri.getHost();
        if (host == null) {
            throw new URISyntaxException(url, "Missing host");
        }
        host = host.toLowerCase();

        int port = uri.getPort();
        boolean isDefaultPort =
                (port == -1) ||
                        (scheme.equals("http") && port == 80) ||
                        (scheme.equals("https") && port == 443);

        String path = uri.getRawPath();
        if (path == null || path.isEmpty()) {
            path = "/";
        }
        if (path.endsWith("/") && path.length() > 1) {
            path = path.substring(0, path.length() - 1);
        }

        String query = uri.getRawQuery();
        return new URI(
                scheme,
                null,
                host,
                isDefaultPort ? -1 : port,
                path,
                query,
                null
        ).toString();
    }

    private static boolean isEncodingBomb(String url) {
        int count = 0;
        for (int i = 0; i < url.length() - 2; i++) {
            if (url.charAt(i) == '%' &&
                    Character.digit(url.charAt(i + 1), 16) != -1 &&
                    Character.digit(url.charAt(i + 2), 16) != -1) {
                count++;
            }
            if (count > 20) return true;
        }
        return false;
    }

    public static void extractProductData(Document document) {
        Elements products = document.select("li.product");
        for (Element product : products) {
            String productName = product.select(".product-name").text();
            String price = product.select(".product-price").text();
            String imgUrl = product.select(".product-image").attr("src");
            publishProduct(productName, price, imgUrl);
        }
    }

    private static void publishProduct(String name, String price, String img) {
        try (Jedis jedis = getJedis()) {
            jedis.rpush("products", String.join("|", name, price, img));
        }
    }

    public static String getDomain(String url) throws URISyntaxException {
        URI uri = new URI(url);
        String host = uri.getHost();
        if (host.startsWith("www.")) {
            return host.substring(4);
        }
        return host;
    }

    public static boolean acquireDomainLock(String domain, int delay,Jedis jedis) {
        String key = "domain:lock:" + domain;

        SetParams params = new SetParams()
                .nx()
                .px(delay);

        String result = jedis.set(key, "1", params);
        return "OK".equals(result);
    }

    public static boolean isValidData(String url) throws URISyntaxException {
        if (url == null || url.isBlank()) return false;

        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return false;
        }

        int hashIndex = url.indexOf('#');
        if (hashIndex != -1) {
            url = url.substring(0, hashIndex);
        }

        String lower = url.toLowerCase();
        if (lower.endsWith(".jpg") ||
                lower.endsWith(".jpeg") ||
                lower.endsWith(".png") ||
                lower.endsWith(".gif") ||
                lower.endsWith(".svg") ||
                lower.endsWith(".pdf") ||
                lower.endsWith(".zip") ||
                lower.endsWith(".rar") ||
                lower.endsWith(".exe") ||
                lower.endsWith(".mp4") ||
                lower.endsWith(".mp3") ||
                lower.endsWith(".avi") ||
                lower.endsWith(".mov")) {
            return false;
        }

        if (isEncodingBomb(url)) return false;
        if (lower.contains("facebook.com") ||
                lower.contains("instagram.com") ||
                lower.contains("linkedin.com") ||
                lower.contains("twitter.com") ||
                lower.contains("x.com") ||
                lower.contains("youtube.com") ||
                lower.contains("play.google.com") ||
                lower.contains("apps.apple.com")) {
            return false;
        }

        try {
            URI uri = new URI(url);
            String query = uri.getRawQuery();
            if (query != null && query.length() > 300) {
                return false;
            }
            if (uri.getHost() == null) return false;
        } catch (URISyntaxException e) {
            return false;
        }

        return true;
    }

    public static boolean isDuplicateContent(String html,Jedis jedis) {
        String contentHash =
                Hashing.sha256()
                        .hashString(html, StandardCharsets.UTF_8)
                        .toString();

        if (jedis.sadd("content:hashes", contentHash) == 0) {
            return true;
        }
        return false;
    }

}
