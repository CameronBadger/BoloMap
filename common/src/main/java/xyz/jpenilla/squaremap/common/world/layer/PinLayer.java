package xyz.jpenilla.squaremap.common.world.layer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.framework.qual.DefaultQualifier;
import xyz.jpenilla.squaremap.api.Key;
import xyz.jpenilla.squaremap.api.LayerProvider;
import xyz.jpenilla.squaremap.api.marker.Marker;
import xyz.jpenilla.squaremap.api.marker.MarkerOptions;
import xyz.jpenilla.squaremap.common.Logging;
import xyz.jpenilla.squaremap.common.config.Messages;
import xyz.jpenilla.squaremap.common.config.WorldConfig;
import xyz.jpenilla.squaremap.common.pin.Pin;
import xyz.jpenilla.squaremap.common.pin.PinIcons;
import xyz.jpenilla.squaremap.common.pin.PinStore;

import static xyz.jpenilla.squaremap.api.Point.point;

/**
 * Bolomap: draws a world's pins on the map.
 *
 * <p>The markers are rebuilt from the store each time the map's marker data is written, so a
 * pin added in game appears on its own, with no render and no reload.</p>
 */
@DefaultQualifier(NonNull.class)
public final class PinLayer implements LayerProvider {
    public static final Key KEY = Key.of("bolomap-pins");

    private final PinStore pins;
    private final WorldConfig config;

    public PinLayer(final PinStore pins, final WorldConfig config) {
        this.pins = pins;
        this.config = config;
    }

    @Override
    public String getLabel() {
        return Messages.UI_PIN_LAYER_LABEL;
    }

    @Override
    public boolean showControls() {
        return this.config.PINS_SHOW_CONTROLS;
    }

    @Override
    public boolean defaultHidden() {
        return this.config.PINS_DEFAULT_HIDDEN;
    }

    @Override
    public int layerPriority() {
        return this.config.PINS_LAYER_PRIORITY;
    }

    @Override
    public int zIndex() {
        return this.config.PINS_Z_INDEX;
    }

    @Override
    public Collection<Marker> getMarkers() {
        final List<Pin> all = this.pins.all();
        if (all.isEmpty()) {
            return List.of();
        }
        final int size = this.config.PINS_ICON_SIZE;
        final List<Marker> markers = new ArrayList<>(all.size());
        for (final Pin pin : all) {
            if (!PinIcons.has(pin.icon())) {
                continue; // its image has gone from the library; drawing it would break the page
            }
            final MarkerOptions options = MarkerOptions.builder()
                .hoverTooltip(Logging.replace(Messages.UI_PIN_HOVER_HTML,
                    "name", escapeHtml(pin.name())))
                // A labelled pin shows its name on the map rather than only on hover.
                .hoverTooltipPermanent(pin.label())
                .clickTooltip(Logging.replace(Messages.UI_PIN_CLICK_HTML,
                    "name", escapeHtml(pin.name()),
                    "owner", escapeHtml(pin.ownerName()),
                    "x", pin.x(),
                    "y", pin.y(),
                    "z", pin.z()))
                .build();
            markers.add(Marker.icon(point(pin.x(), pin.z()), PinIcons.key(pin.icon()), size)
                .markerOptions(options));
        }
        return markers;
    }

    /**
     * Pin names and owner names reach the web page as HTML. Names are checked when a pin is
     * made, but a hand-edited pins.json is not, so escape here as well.
     *
     * @param text the text
     * @return the text, safe to put in the page
     */
    private static String escapeHtml(final String text) {
        final StringBuilder out = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            final char c = text.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}
