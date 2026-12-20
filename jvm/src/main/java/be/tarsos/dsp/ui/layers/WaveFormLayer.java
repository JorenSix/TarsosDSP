/*
*      _______                       _____   _____ _____  
*     |__   __|                     |  __ \ / ____|  __ \ 
*        | | __ _ _ __ ___  ___  ___| |  | | (___ | |__) |
*        | |/ _` | '__/ __|/ _ \/ __| |  | |\___ \|  ___/ 
*        | | (_| | |  \__ \ (_) \__ \ |__| |____) | |     
*        |_|\__,_|_|  |___/\___/|___/_____/|_____/|_|     
*                                                         
* -------------------------------------------------------------
*
* TarsosDSP is developed by Joren Six at IPEM, University Ghent
*  
* -------------------------------------------------------------
*
*  Info: http://0110.be/tag/TarsosDSP
*  Github: https://github.com/JorenSix/TarsosDSP
*  Releases: http://0110.be/releases/TarsosDSP/
*  
*  TarsosDSP includes modified source code by various authors,
*  for credits and info, see README.
* 
*/

package be.tarsos.dsp.ui.layers;

import be.tarsos.dsp.AudioDispatcher;
import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.AudioProcessor;
import be.tarsos.dsp.ui.Axis;
import be.tarsos.dsp.ui.CoordinateSystem;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.io.File;

/** Draws the visible min/max envelope at approximately one bucket per pixel. */
public class WaveFormLayer extends AnalysisLayer {
    private final CoordinateSystem cs;
    private final File audioFile;
    private WaveformSummary summary;

    public WaveFormLayer(CoordinateSystem cs, File audioFile) {
        this.cs = cs;
        this.audioFile = audioFile;
    }

    @Override public void draw(Graphics2D graphics) {
        float start = cs.getMin(Axis.X);
        float end = cs.getMax(Axis.X);
        graphics.setColor(Color.GRAY);
        graphics.drawLine((int) start, 0, (int) end, 0);
        if (summary == null) return;
        graphics.setColor(Color.BLACK);
        double scale = cs.getDelta(Axis.Y) / 2.0;
        double pixelHeight = 1 / Math.abs(graphics.getTransform().getScaleY());
        Rectangle2D.Double rect = new Rectangle2D.Double();
        summary.visible(start, end, Math.abs(graphics.getTransform().getScaleX()), (left, right, low, high) -> {
            rect.setRect(left, low * scale, right - left, Math.max(pixelHeight, (high - low) * scale));
            graphics.fill(rect);
        });
    }

    @Override void refresh() { initialise(); }

    public void initialise() {
        submit(task -> {
            AudioDispatcher dispatcher = task.open(audioFile, 4096, 0);
            dispatcher.setZeroPadLastBuffer(false);
            WaveformSummary.Builder builder = new WaveformSummary.Builder();
            dispatcher.addAudioProcessor(new AudioProcessor() {
                @Override public boolean process(AudioEvent event) {
                    builder.append(event.getFloatBuffer());
                    return true;
                }
                @Override public void processingFinished() {}
            });
            dispatcher.run();
            if (task.isCancelled()) throw new InterruptedException();
            WaveformSummary result = builder.finish(dispatcher.getFormat().getSampleRate());
            return () -> summary = result;
        });
    }

    @Override public String getName() { return "Waveform layer"; }
}
