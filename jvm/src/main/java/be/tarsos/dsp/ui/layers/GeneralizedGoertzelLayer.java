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

import java.awt.Color;
import java.awt.Graphics2D;
import java.io.File;
import java.util.Map;
import java.util.TreeMap;

import be.tarsos.dsp.AudioDispatcher;
import be.tarsos.dsp.pitch.GeneralizedGoertzel;
import be.tarsos.dsp.ui.Axis;
import be.tarsos.dsp.ui.CoordinateSystem;
import be.tarsos.dsp.util.PitchConverter;

public class GeneralizedGoertzelLayer extends AnalysisLayer{

	private TreeMap<Double, double[]> features;
	private final CoordinateSystem cs;
	private final File audioFile;
	

	private double maxSpectralEnergy = 0;
	private final javax.swing.Timer debounce = new javax.swing.Timer(150, e -> calculateFeatures());
	private float xMin, xMax, yMin, yMax;
	private float[] binStartingPointsInCents;
	private float binWith;// in seconds
	private float binHeight;// in cents

	

	public GeneralizedGoertzelLayer(CoordinateSystem cs, File audioFile, int binHeightInCents) {
		this.cs = cs;		
		this.audioFile = audioFile;
		debounce.setRepeats(false);
	}

	public void draw(Graphics2D graphics) {
		
		if (xMin != cs.getMin(Axis.X) || xMax != cs.getMax(Axis.X)
				|| yMin != cs.getMin(Axis.Y) || yMax != cs.getMax(Axis.Y)) refresh();
		
		if(features != null){
			Map<Double, double[]> spectralInfoSubMap = features.subMap(
					cs.getMin(Axis.X) / 1000.0, cs.getMax(Axis.X) / 1000.0);
			for (Map.Entry<Double, double[]> column : spectralInfoSubMap.entrySet()) {
				double timeStart = column.getKey();// in seconds
				double[] spectralEnergy = column.getValue();// in cents
	
				// draw the pixels
				for (int i = 0; i < spectralEnergy.length; i++) {
					Color color = Color.black;
					float centsStartingPoint = binStartingPointsInCents[i];
					// only draw the visible frequency range
					if (centsStartingPoint >= cs.getMin(Axis.Y)
							&& centsStartingPoint <= cs.getMax(Axis.Y)) {
						
						double factor = spectralEnergy[i] / maxSpectralEnergy;
						int greyValue = 255 - (int) (factor * 255) ;
						greyValue = Math.max(0, greyValue);
						color = new Color(greyValue, greyValue, greyValue);
						graphics.setColor(color);
						graphics.fillRect((int) Math.round(timeStart * 1000),
								Math.round(centsStartingPoint),
								(int) Math.round(binWith * 1000),
								(int) Math.ceil(binHeight));
					}
				}
			}
		}
	}
	
	

	
	@Override void refresh() {
		cancelAnalysis();
		xMin = cs.getMin(Axis.X);
		xMax = cs.getMax(Axis.X);
		yMin = cs.getMin(Axis.Y);
		yMax = cs.getMax(Axis.Y);
		debounce.restart();
	}

	@Override public void detach() {
		debounce.stop();
		super.detach();
	}

	public void calculateFeatures() {
		debounce.stop();
		double start = Math.max(0, cs.getMin(Axis.X) / 1000.0);
		double end = cs.getMax(Axis.X) / 1000.0;
		double low = cs.getMin(Axis.Y);
		double high = cs.getMax(Axis.Y);
		submit(task -> {
			int size = 8000, hop = 500, steps = 50;
			AudioDispatcher adp = task.open(audioFile, size, size - hop);
			float rate = adp.getFormat().getSampleRate();
			float width = hop / rate;
			float height = (float) ((high - low) / steps);
			double[] frequencies = new double[steps];
			float[] bins = new float[steps];
			for (int i = 0; i < steps; i++) {
				bins[i] = (float) (low + i * height);
				frequencies[i] = PitchConverter.absoluteCentToHertz(bins[i]);
			}
			TreeMap<Double, double[]> results = new TreeMap<>();
			adp.skip(start);
			adp.addAudioProcessor(new GeneralizedGoertzel(rate, size, frequencies,
					(time, detected, powers, all, values) -> {
						double timestamp = start + results.size() * (double) width;
						if (timestamp >= end) {
							adp.stop();
							return;
						}
						for (int i = 0; i < values.length; i++)
							values[i] = 20 * Math.log10(1 + Math.abs(values[i]));
						results.put(timestamp, values);
					}));
			adp.run();
			double peak = 0;
			for (double[] values : results.values())
				for (double value : values) peak = Math.max(value, peak);
			double maximum = peak;
			return () -> {
				binWith = width;
				binHeight = height;
				binStartingPointsInCents = bins;
				maxSpectralEnergy = maximum;
				features = results;
			};
		});
	}

	@Override
	public String getName() {
		return "Generalized Goertzel Layer";
	}

}
