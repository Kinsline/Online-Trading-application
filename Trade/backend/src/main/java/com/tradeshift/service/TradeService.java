package com.tradeshift.service;

import com.tradeshift.Repositories.HoldingRepository;
import com.tradeshift.Repositories.OrderRepository;
import com.tradeshift.Repositories.UserRepository;
import com.tradeshift.dto.OrderRequest;
import com.tradeshift.entities.Holding;
import com.tradeshift.entities.Order;
import com.tradeshift.entities.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class TradeService {

    private final OrderRepository orderRepo;
    private final HoldingRepository holdingRepo;
    private final MarketDataService market;
    private final UserRepository userRepo;

    public TradeService(OrderRepository orderRepo,
                        HoldingRepository holdingRepo,
                        MarketDataService market,
                        UserRepository userRepo) {
        this.orderRepo = orderRepo;
        this.holdingRepo = holdingRepo;
        this.market = market;
        this.userRepo = userRepo;
    }

    @Transactional
    public Order execute(OrderRequest req, UUID userId) {
        BigDecimal price = market.getPrice(req.getSymbol());

        // ✅ Fetch managed User
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // ✅ Create and save Order
        Order order = new Order();
        order.setUser(user);
        order.setSymbol(req.getSymbol());
        order.setOrderType(req.getSide());
        order.setQuantity(req.getQuantity().doubleValue());
        order.setPrice(price.doubleValue());
        order.setStatus("EXECUTED");
        order.setOrderTime(LocalDateTime.now());
        orderRepo.save(order);

        // ✅ Fetch or create Holding
        Holding holding = holdingRepo.findByUserAndSymbol(user, req.getSymbol())
                .orElse(new Holding());
        holding.setUser(user);
        holding.setSymbol(req.getSymbol());

        BigDecimal currentQty = holding.getQuantity() != null ? holding.getQuantity() : BigDecimal.ZERO;

        // Validate SELL quantity
        if ("SELL".equalsIgnoreCase(req.getSide()) && currentQty.compareTo(req.getQuantity()) < 0) {
            throw new RuntimeException("Insufficient holdings to sell");
        }

        // Update quantity
        BigDecimal newQty = "BUY".equalsIgnoreCase(req.getSide())
                ? currentQty.add(req.getQuantity())
                : currentQty.subtract(req.getQuantity());
        holding.setQuantity(newQty);

        // ✅ Update avg price only for BUY
        if ("BUY".equalsIgnoreCase(req.getSide())) {
            BigDecimal oldAvg = holding.getAvgPrice() == null ? BigDecimal.ZERO : holding.getAvgPrice();
            BigDecimal totalCost = currentQty.multiply(oldAvg).add(req.getQuantity().multiply(price));
            BigDecimal totalShares = currentQty.add(req.getQuantity());
            BigDecimal avgPrice = totalShares.compareTo(BigDecimal.ZERO) > 0
                    ? totalCost.divide(totalShares, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            holding.setAvgPrice(avgPrice);
        }

        holdingRepo.save(holding);
        return order;
    }
}
