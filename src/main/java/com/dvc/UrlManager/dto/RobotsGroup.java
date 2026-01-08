package com.dvc.UrlManager.dto;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class RobotsGroup {
    public Set<String> userAgents = new HashSet<>();
    public List<String> disallow = new ArrayList<>();
    public List<String> allow = new ArrayList<>();
    public Integer crawlDelaySeconds = null;
}
