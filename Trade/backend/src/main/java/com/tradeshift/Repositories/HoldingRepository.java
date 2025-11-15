package com.tradeshift.Repositories;

import com.tradeshift.entities.Holding;
import com.tradeshift.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface HoldingRepository extends JpaRepository<Holding, UUID> {

   
    List<Holding> findByUser(User user);
  
    List<Holding> findByUser_Id(UUID userId);

 
    Optional<Holding> findByUser_IdAndSymbol(UUID userId, String symbol);

    Optional<Holding> findByUserAndSymbol(User user, String symbol);
}
