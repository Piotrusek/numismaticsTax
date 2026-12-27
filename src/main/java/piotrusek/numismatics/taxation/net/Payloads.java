package piotrusek.numismatics.taxation.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import piotrusek.numismatics.taxation.numismaticsTax;

public final class Payloads {
    /** Serverbound packets are limited to 32 KiB. */
    public static final int MAX_SAVE_LENGTH = 30_000;
    private static final int MAX_SEND_LENGTH = 300_000;

    private Payloads() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(numismaticsTax.MODID, path));
    }

    public record SyncRules(String json) implements CustomPacketPayload {
        public static final Type<SyncRules> TYPE = Payloads.type("sync_rules");
        public static final StreamCodec<ByteBuf, SyncRules> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(MAX_SEND_LENGTH), SyncRules::json, SyncRules::new);

        @Override
        public Type<SyncRules> type() {
            return TYPE;
        }
    }

    public record OpenEditor(String json, int revision) implements CustomPacketPayload {
        public static final Type<OpenEditor> TYPE = Payloads.type("open_editor");
        public static final StreamCodec<ByteBuf, OpenEditor> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(MAX_SEND_LENGTH), OpenEditor::json,
                ByteBufCodecs.VAR_INT, OpenEditor::revision, OpenEditor::new);

        @Override
        public Type<OpenEditor> type() {
            return TYPE;
        }
    }

    public record SaveRules(String json, int revision) implements CustomPacketPayload {
        public static final Type<SaveRules> TYPE = Payloads.type("save_rules");
        public static final StreamCodec<ByteBuf, SaveRules> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(MAX_SAVE_LENGTH), SaveRules::json,
                ByteBufCodecs.VAR_INT, SaveRules::revision, SaveRules::new);

        @Override
        public Type<SaveRules> type() {
            return TYPE;
        }
    }
}
