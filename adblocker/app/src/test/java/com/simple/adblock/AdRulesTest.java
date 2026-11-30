package com.simple.adblock;

import static org.junit.Assert.*;
import org.junit.Test;

public class AdRulesTest {
    @Test public void recognizesAdScreens() {
        assertTrue(AdRules.isAdScreen("com.google.android.gms.ads.AdActivity"));
        assertTrue(AdRules.isAdScreen("com.applovin.adview.AppLovinFullscreenActivity"));
        assertTrue(AdRules.isAdScreen("com.unity3d.services.ads.adunit.AdUnitActivity"));
        assertTrue(AdRules.isAdScreen("com.ironsource.sdk.controller.ControllerActivity"));
        assertTrue(AdRules.isAdScreen("com.bytedance.sdk.openadsdk.stub.activity.Stub_Standard_Portrait_Activity"));
        assertFalse(AdRules.isAdScreen("com.unity3d.player.UnityPlayerActivity"));
        assertFalse(AdRules.isAdScreen("com.supercell.clashofclans.GameApp"));
        assertFalse(AdRules.isAdScreen(null));
    }

    @Test public void recognizesCloseButtons() {
        assertTrue(AdRules.isCloseLabel("Close"));
        assertTrue(AdRules.isCloseLabel(" Skip Ad "));
        assertTrue(AdRules.isCloseLabel("×"));
        assertTrue(AdRules.isCloseLabel("Close Ad (5)"));
        assertTrue(AdRules.isCloseLabel("דלג"));
        assertFalse(AdRules.isCloseLabel("Install"));
        assertFalse(AdRules.isCloseLabel("Learn more"));
        assertFalse(AdRules.isCloseLabel("Closer look at our new game"));
        assertTrue(AdRules.isCloseViewId("com.game:id/ad_close_button"));
        assertTrue(AdRules.isCloseViewId("com.game:id/btn_skip"));
        assertFalse(AdRules.isCloseViewId("com.game:id/install_button"));
    }
}
