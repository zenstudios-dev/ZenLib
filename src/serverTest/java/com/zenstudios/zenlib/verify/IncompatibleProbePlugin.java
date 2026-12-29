package com.zenstudios.zenlib.verify;

import com.zenstudios.zenlib.api.ZenLibApi;
import com.zenstudios.zenlib.api.ZenLibProvider;
import com.zenstudios.zenlib.api.ZenVersion;
import org.bukkit.plugin.java.JavaPlugin;

/** Disposable probe verifying incompatible ZenLib version detection on a live server. */
public final class IncompatibleProbePlugin extends JavaPlugin {

  private static final ZenVersion UNSATISFIABLE = ZenVersion.parse("99.0.0");

  @Override
  public void onEnable() {
    ZenLibApi api = getServer().getServicesManager().load(ZenLibApi.class);
    if (api == null) {
      api = ZenLibProvider.find().orElse(null);
    }
    if (api == null || !api.isApiCompatible(UNSATISFIABLE)) {
      getLogger()
          .severe(
              "ZENLIB_INCOMPATIBLE_PROBE: Detected incompatible ZenLib API "
                  + (api == null ? "none" : api.apiVersion())
                  + ", required "
                  + UNSATISFIABLE
                  + ". Disabling cleanly.");
      getServer().getPluginManager().disablePlugin(this);
      return;
    }
    getLogger().severe("ZENLIB_INCOMPATIBLE_PROBE: UNEXPECTED_ENABLE");
  }
}
