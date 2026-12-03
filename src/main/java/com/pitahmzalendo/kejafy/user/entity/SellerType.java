package com.pitahmzalendo.kejafy.user.entity;

/**
 * What kind of seller an AGENT-role account is. Everyone who lists goes
 * through the same KYC application and gets the AGENT role; this records
 * who they are, since each has different needs and willingness to pay:
 *
 * AGENT     - a professional managing other people's properties.
 * OWNER     - an individual advertising their own property.
 * DEVELOPER - marketing units in a development project.
 */
public enum SellerType {
    AGENT,
    OWNER,
    DEVELOPER
}
