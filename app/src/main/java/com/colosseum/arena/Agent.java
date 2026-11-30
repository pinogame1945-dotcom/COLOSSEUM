package com.colosseum.arena;

import java.util.List;

interface Agent {
    String name();
    String reply(String channel, List<Message> history) throws Exception;
}
final class Message {
    final String author, text;
    Message(String author, String text) { this.author=author; this.text=text; }
}
final class DemoAgent implements Agent {
    private final String name;
    private final String[] lines;
    private int count=0;
    DemoAgent(String name, String... lines) { this.name=name; this.lines=lines; }
    public String name() { return name; }
    public String reply(String channel,List<Message> history) throws Exception {
        Thread.sleep(750);
        return lines[(count++) % lines.length];
    }
}
