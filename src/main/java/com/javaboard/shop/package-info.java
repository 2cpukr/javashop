/**
 * javashop: the shop module that sits on javaboard. Its classes live under {@code com.javaboard.shop}, so javaboard's
 * own scan finds its beans, entities and repositories with nothing more to set up. A site has a shop when its build
 * adds {@code com.javaboard:javashop}, and none when it leaves it out.
 * <p>
 * The shop keeps its own settings and personal data apart from the core: its tables start with {@code shop_}, its
 * migrations with {@code V2000__}, and it shares only the sign-in account with javaboard.
 */
package com.javaboard.shop;
