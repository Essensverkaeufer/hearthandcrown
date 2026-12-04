package com.hearthandcrown.api;

import com.hearthandcrown.api.model.CitizenTier;
import com.hearthandcrown.api.model.NeedStatus;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.Trait;

import java.util.List;
import java.util.UUID;

/**
 * Public read contract for a TownVillager's identity, skills, and morale.
 */
public interface IVillagerProfile {

    UUID getVillagerId();

    String getFullName();

    CitizenTier getTier();

    ProfessionType getProfession();

    int getSkillLevel(ProfessionType job);

    float getHappiness();

    List<Trait> getTraits();

    List<NeedStatus> getUnmetNeeds();
}
