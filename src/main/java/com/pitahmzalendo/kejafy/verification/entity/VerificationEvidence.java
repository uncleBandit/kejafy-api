package com.pitahmzalendo.kejafy.verification.entity;

/**
 * What a verification decision was based on. At least one is required to
 * verify; INSPECTED also requires SITE_VISIT, and OTHER requires notes.
 */
public enum VerificationEvidence {
    /** Title deed, lease, allotment letter or similar, in the owner's name. */
    OWNERSHIP_DOCUMENT,
    /** Written authority from the owner for this agent to market the property. */
    AGENT_AUTHORITY,
    /** Someone from KejaFy visited the property. */
    SITE_VISIT,
    /** The listing's videos and photos were confirmed to show this property. */
    MEDIA_MATCHES_PROPERTY,
    /** The owner was contacted directly and confirmed the listing. */
    OWNER_CONTACT_CONFIRMED,
    OTHER
}
