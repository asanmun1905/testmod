package com.frieren.magic.registry;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.mana.ManaData;
import com.frieren.magic.mana.PlayerMagicSession;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, FrierenMagic.MOD_ID);

    public static final Supplier<AttachmentType<PlayerMagicSession>> MAGIC_SESSION =
            ATTACHMENT_TYPES.register("magic_session", () -> AttachmentType.builder(
                    PlayerMagicSession::new).build());

    public static final Supplier<AttachmentType<ManaData>> MANA = ATTACHMENT_TYPES.register(
            "mana",
            () -> AttachmentType.builder(ManaData::new)
                    .serialize(ManaData.CODEC)
                    .copyOnDeath() // Mantiene el progreso y maná al reaparecer
                    .build()
    );

    public static final Supplier<AttachmentType<com.frieren.magic.mana.WizardProfileData>> PROFILE = ATTACHMENT_TYPES.register(
            "profile",
            () -> AttachmentType.builder(com.frieren.magic.mana.WizardProfileData::new)
                    .serialize(com.frieren.magic.mana.WizardProfileData.CODEC)
                    .copyOnDeath()
                    .build()
    );

    public static final Supplier<AttachmentType<com.frieren.magic.aondor.AonKnowledgeData>> AON_KNOWLEDGE = ATTACHMENT_TYPES.register(
            "aon_knowledge",
            () -> AttachmentType.builder(com.frieren.magic.aondor.AonKnowledgeData::new)
                    .serialize(com.frieren.magic.aondor.AonKnowledgeData.CODEC)
                    .copyOnDeath()
                    .build()
    );
}
