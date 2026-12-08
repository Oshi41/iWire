package o41i.uc.api.network;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class NetworkSettingsScreen extends Screen {
    private final Screen parent;
    private final NetworkSettings settings;
    private final Runnable save;
    private EditBox maxPathHops;
    private EditBox maxVisited;
    private EditBox flushTicks;
    private Button experimental;

    public NetworkSettingsScreen(Screen parent, NetworkSettings settings, Runnable save) {
        super(Component.translatable("config.universal_conduits.network"));
        this.parent=parent;
        this.settings=settings;
        this.save=save;
    }

    @Override
    protected void init() {
        int y=35;
        maxPathHops=edit(y,"config.universal_conduits.max_path_hops",settings.maxPathHops());
        y+=36;
        maxVisited=edit(y,"config.universal_conduits.max_visited",settings.maxVisited());
        y+=36;
        flushTicks=edit(y,"config.universal_conduits.stats_flush_ticks",settings.flushTicks());
        y+=42;
        experimental=Button.builder(experimentalText(),button->{
            settings.setEnableExperimentalTransfers(!settings.enableExperimentalTransfers());
            button.setMessage(experimentalText());
        }).bounds(width/2-100,y,200,20).build();
        addRenderableWidget(experimental);
        addRenderableWidget(Button.builder(Component.translatable("gui.done"),button->saveAndClose())
                .bounds(width/2-102,height-32,100,20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"),button->close())
                .bounds(width/2+2,height-32,100,20).build());
    }

    private EditBox edit(int y,String translation,int value) {
        EditBox box=new EditBox(font,width/2-100,y+10,200,20,Component.translatable(translation));
        box.setValue(Integer.toString(value));
        box.setResponder(text->{});
        addRenderableWidget(box);
        return box;
    }

    private Component experimentalText() {
        return Component.translatable(settings.enableExperimentalTransfers()
                ?"config.universal_conduits.experimental_enabled"
                :"config.universal_conduits.experimental_disabled");
    }

    private void saveAndClose() {
        try {
            settings.setMaxPathHops(Integer.parseInt(maxPathHops.getValue()));
            settings.setMaxVisited(Integer.parseInt(maxVisited.getValue()));
            settings.setFlushTicks(Integer.parseInt(flushTicks.getValue()));
            save.run();
        } catch(RuntimeException ignored) {
            return;
        }
        close();
    }

    private void close() {
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics graphics,int mouseX,int mouseY,float partialTick) {
        super.render(graphics,mouseX,mouseY,partialTick);
        graphics.drawCenteredString(font,title,width/2,12,0xFFFFFF);
        graphics.drawString(font,Component.translatable("config.universal_conduits.max_path_hops"),width/2-100,35,0xFFFFFF);
        graphics.drawString(font,Component.translatable("config.universal_conduits.max_visited"),width/2-100,71,0xFFFFFF);
        graphics.drawString(font,Component.translatable("config.universal_conduits.stats_flush_ticks"),width/2-100,107,0xFFFFFF);
    }
}
