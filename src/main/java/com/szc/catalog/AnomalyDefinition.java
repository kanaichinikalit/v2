package com.szc.catalog;

import net.minecraft.resources.ResourceLocation;

/** Uma anomalia definida em data/szcatalog/anomalies/*.json */
public class AnomalyDefinition {
    public final ResourceLocation entity;
    /** ZAYIN, TETH, HE, WAW, ALEPH (Lobotomy Corp) ou SAFE, EUCLID, KETER, THAUMIEL, APOLLYON (SCP). */
    public final String classification;
    /** Estágio (1 ou 2) em que a classificação aparece no livro. */
    public final int revealAt;

    public AnomalyDefinition(ResourceLocation entity, String classification, int revealAt) {
        this.entity = entity;
        this.classification = classification;
        this.revealAt = revealAt;
    }
}
