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


package be.tarsos.dsp.example.gui;

import java.awt.GridLayout;
import java.lang.reflect.InvocationTargetException;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.example.TarsosDSPExampleStarter;
import be.tarsos.dsp.example.unverified.PitchDetectionPanel;
import be.tarsos.dsp.pitch.PitchDetectionHandler;
import be.tarsos.dsp.pitch.PitchDetectionResult;
import be.tarsos.dsp.pitch.PitchProcessor;
import be.tarsos.dsp.pitch.PitchProcessor.PitchEstimationAlgorithm;

public class PitchDetectorExample extends JFrame implements PitchDetectionHandler {

	/**
	 * 
	 */
	private static final long serialVersionUID = 3501426880288136245L;

	private final JTextArea textArea;

	
	private volatile PitchProcessor processor;

	public PitchDetectorExample() {
		this.setLayout(new GridLayout(0, 1, 0, 10));
		this.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		this.setTitle("Pitch detector");
		processor = new PitchProcessor(PitchEstimationAlgorithm.YIN, 44100, 1024, this);
		add(new MicrophoneInputPanel(1024, dispatcher -> dispatcher.addAudioProcessor(new be.tarsos.dsp.AudioProcessor() {
			@Override public boolean process(AudioEvent event) { return processor.process(event); }
			@Override public void processingFinished() { processor.processingFinished(); }
		})));

		JPanel pitchDetectionPanel = new PitchDetectionPanel(event ->
				processor = new PitchProcessor(PitchEstimationAlgorithm.valueOf(event.getActionCommand()), 44100, 1024, this));
		pitchDetectionPanel.setLayout(new GridLayout(0, 2));
		add(pitchDetectionPanel);
	
		
		textArea = new JTextArea();
		textArea.setEditable(false);
		add(new JScrollPane(textArea));
	}


	
	public static void main(String... strings) throws InterruptedException,
			InvocationTargetException {
		DemoStyle.open(PitchDetectorExample::new, 620, 570);
	}


	@Override
	public void handlePitch(PitchDetectionResult pitchDetectionResult,AudioEvent audioEvent) {
		if(pitchDetectionResult.getPitch() != -1){
			double timeStamp = audioEvent.getTimeStamp();
			float pitch = pitchDetectionResult.getPitch();
			float probability = pitchDetectionResult.getProbability();
			double rms = audioEvent.getRMS() * 100;
			String message = String.format("Pitch detected at %.2fs: %.2fHz ( %.2f probability, RMS: %.5f )\n", timeStamp,pitch,probability,rms);
			javax.swing.SwingUtilities.invokeLater(() -> DemoStyle.append(textArea, message));
		}
	}

	public static class PitchDetectorStarter extends TarsosDSPExampleStarter {

		@Override
		public String name() {
			return "Pitch detector";
		}

		@Override
		public String description(){
			return "Compare pitch algorithms on microphone input.";
		}

		@Override
		public void start(String... args) {
			try {
				PitchDetectorExample.main(args);
			} catch (InvocationTargetException e) {
				throw new RuntimeException(e);
			} catch (InterruptedException e) {
				throw new RuntimeException(e);
			}
		}
	}
}
