package com.inmaytide.orbit.iam.module.file.service;

/** Checks the authoritative business data of one IAM file reference producer. */
public interface FileReferenceUsageSource {

    /**
     * Checks committed usage regardless of whether Core has consumed the latest event.
     *
     * @param id canonical file identifier
     * @return whether an active business object references the file
     */
    boolean isInUse(String id);
}
