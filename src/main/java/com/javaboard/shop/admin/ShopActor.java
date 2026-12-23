package com.javaboard.shop.admin;

/** Who did what the shop's log records. */
public enum ShopActor {
    ADMIN("관리자"), MEMBER("회원"), VISITOR("방문자"), SYSTEM("자동");

    private final String label;

    ShopActor(String label) {
        this.label = label;
    }

    public String label() { return label; }

    /** Whether the log screen masks who and from where until a super administrator asks. */
    public boolean masked() { return this == MEMBER || this == VISITOR; }
}
