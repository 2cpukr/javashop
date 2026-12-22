package com.javaboard.shop.dto;

/** A row of the administrators' orders list: the order with its lines, and how it is being sent. */
public record AdminOrderRow(OrderView view, Delivery delivery) {
}
