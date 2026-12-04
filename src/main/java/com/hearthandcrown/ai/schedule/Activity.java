package com.hearthandcrown.ai.schedule;

/** What a villager is supposed to be doing right now. */
public enum Activity {
    /** Night: go to the claimed bed and sleep. */
    SLEEP,
    /** Morning hour: get up and eat breakfast. */
    WAKE,
    /** Work shift: take work tasks or work at the claimed workplace. */
    WORK,
    /** Evening: tavern, market or village square. */
    SOCIAL
}
