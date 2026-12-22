package com.snowikss.fadedmarks;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.ClientSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;

/** Found and created by Simple Voice Chat itself, so the mod works without it too. */
@ForgeVoicechatPlugin
public final class VoicePlugin implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return FadedMarks.MODID;
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(ClientSoundEvent.class, e -> Voice.hear(e.getRawAudio()));
        registration.registerEvent(ClientReceiveSoundEvent.EntitySound.class, e -> Voice.hear(e.getRawAudio()));
        registration.registerEvent(ClientReceiveSoundEvent.LocationalSound.class, e -> Voice.hear(e.getRawAudio()));
        registration.registerEvent(ClientReceiveSoundEvent.StaticSound.class, e -> Voice.hear(e.getRawAudio()));
    }
}
