package com.pitahmzalendo.kejafy.listing.entity;

/**
 * How thoroughly the KejaFy team has checked a listing. Set only by an
 * admin through VerificationService, never bought.
 *
 * DOCUMENTS_CHECKED - ownership or authority documents and the listing's
 *                     media were checked remotely.
 * INSPECTED         - someone from KejaFy visited the property.
 */
public enum VerificationLevel {
    DOCUMENTS_CHECKED,
    INSPECTED
}
