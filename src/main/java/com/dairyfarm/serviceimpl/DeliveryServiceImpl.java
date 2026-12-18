package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.enums.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.exception.ResourceNotFoundException;
import com.dairyfarm.repository.*;
import com.dairyfarm.service.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@PreAuthorize("hasRole('ADMIN')")
public class DeliveryServiceImpl implements DeliveryService {
    @Autowired private DeliveryRepository deliveries;

    @Autowired private OrderWorkflow workflow;

    @Autowired private NotificationService notifications;

    @Override
    public DeliveryResponse assignDelivery(DeliveryRequest request) {
        Order order = workflow.lock(request.getOrderId());
        if (order.getOrderStatus() != OrderStatus.CONFIRMED
                && order.getOrderStatus() != OrderStatus.PACKED) {
            throw new ApiException("Assign a confirmed or packed order");
        }
        Delivery delivery = deliveries.findByOrder(order).orElseGet(Delivery::new);
        delivery.setOrder(order);
        delivery.setDeliveryPersonName(request.getDeliveryPersonName().trim());
        delivery.setDeliveryPersonPhone(request.getDeliveryPersonPhone());
        delivery.setDeliveryDate(order.getExpectedDeliveryDate());
        delivery.setDeliverySlot(order.getDeliverySlot());
        delivery.setDeliveryStatus(DeliveryStatus.ASSIGNED);
        notifications.send(order.getUser(), "Delivery assigned for " + order.getOrderNumber());
        return workflow.delivery(deliveries.save(delivery));
    }

    @Override
    public DeliveryResponse updateDeliveryStatus(Long id, DeliveryStatusRequest request) {
        Long orderId =
                deliveries.orderId(id).orElseThrow(() -> new ResourceNotFoundException("Delivery"));
        Order order = workflow.lock(orderId);
        if (request.getDeliveryStatus() == DeliveryStatus.OUT_FOR_DELIVERY) {
            workflow.advance(order, OrderStatus.OUT_FOR_DELIVERY);
        } else if (request.getDeliveryStatus() == DeliveryStatus.DELIVERED) {
            workflow.advance(order, OrderStatus.DELIVERED);
        } else if (request.getDeliveryStatus() == DeliveryStatus.CANCELLED) {
            workflow.cancel(order);
        } else {
            throw new ApiException("Use assignment to change delivery details");
        }
        return workflow.delivery(deliveries.findByOrder(order).orElseThrow());
    }

    @Override
    public Page<DeliveryResponse> getDeliveries(int page, int size) {
        return deliveries.findAll(Pages.of(page, size, "deliveryId")).map(workflow::delivery);
    }
}
