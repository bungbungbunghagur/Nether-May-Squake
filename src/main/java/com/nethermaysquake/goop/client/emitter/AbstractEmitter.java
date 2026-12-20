package com.nethermaysquake.goop.client.emitter;

import com.nethermaysquake.goop.data.Calculatable;
import com.nethermaysquake.goop.data.ModularGoopData;
import java.util.List;

public abstract class AbstractEmitter {
   final List<EntityTypeReference> targets;
   final ModularGoopData goopData;
   final Calculatable count;
   final Calculatable speed;

   public AbstractEmitter(List<EntityTypeReference> targets, ModularGoopData goopData, Calculatable count, Calculatable speed) {
      this.targets = targets;
      this.goopData = goopData;
      this.count = count;
      this.speed = speed;
   }

   abstract EmitterType getType();
}
