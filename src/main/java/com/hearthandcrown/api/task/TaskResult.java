package com.hearthandcrown.api.task;

/** How a claimed {@link WorkTask} ended, reported back to its {@link IWorkTaskSource}. */
public enum TaskResult {
    /** The work was done. */
    SUCCESS,
    /** The work cannot be done (source container empty, target blocked, item missing). Do not retry as-is. */
    FAILED,
    /** The villager gave up without failing (schedule ended, villager died or went away). Safe to hand out again. */
    ABANDONED
}
