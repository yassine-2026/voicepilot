package com.voicepilot.app;

public class Cmd {
    public String action;
    public String arg = "";
    public String arg2 = "";
    public int num = 0;
    public String raw = "";

    public Cmd(String action) {
        this.action = action;
    }

    public Cmd(String action, String arg) {
        this.action = action;
        this.arg = arg == null ? "" : arg;
    }

    public Cmd(String action, String arg, String arg2) {
        this.action = action;
        this.arg = arg == null ? "" : arg;
        this.arg2 = arg2 == null ? "" : arg2;
    }

    public static Cmd of(String a, String arg) {
        return new Cmd(a, arg);
    }

    @Override
    public String toString() {
        return action + (Ar.empty(arg) ? "" : "[" + arg + "]") + (Ar.empty(arg2) ? "" : "[" + arg2 + "]") + (num != 0 ? "{" + num + "}" : "");
    }
}
