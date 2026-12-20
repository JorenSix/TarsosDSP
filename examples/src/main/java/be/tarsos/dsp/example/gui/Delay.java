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

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.lang.reflect.InvocationTargetException;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.border.TitledBorder;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import be.tarsos.dsp.GainProcessor;
import be.tarsos.dsp.effects.DelayEffect;
import be.tarsos.dsp.example.TarsosDSPExampleStarter;
import be.tarsos.dsp.io.jvm.AudioPlayer;

public class Delay extends JFrame {
	
	/**
	 * 
	 */
	private static final long serialVersionUID = -5020248948695915733L;
	private DelayEffect delayEffect;
	private GainProcessor inputGain;
	
	private int defaultInputGain = 100;//%
	private int defaultDelay = 200;//ms
	private int defaultDecay = 50;//%
	
	public Delay() {
		this.setLayout(new BorderLayout());
		this.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		this.setTitle("Echo effect");
		JPanel inputPanel = new MicrophoneInputPanel(1024, dispatcher -> {
			delayEffect = new DelayEffect(defaultDelay / 1000.0, defaultDecay / 100.0,
					dispatcher.getFormat().getSampleRate());
			inputGain = new GainProcessor(defaultInputGain / 100.0);
			dispatcher.addAudioProcessor(inputGain);
			dispatcher.addAudioProcessor(delayEffect);
			dispatcher.addAudioProcessor(new AudioPlayer(dispatcher.getFormat()));
		});

		final JSlider echoLengthSlider = new JSlider(1, 4000);
		echoLengthSlider.setValue(defaultDelay);
		echoLengthSlider.setPaintLabels(true);
		echoLengthSlider.addChangeListener(new ChangeListener(){
			@Override
			public void stateChanged(ChangeEvent arg0) {
				defaultDelay = echoLengthSlider.getValue();
				if (delayEffect != null) {
					double echoLength = echoLengthSlider.getValue() / 1000.0;
					delayEffect.setEchoLength(echoLength);
				}
				
			}
			
		});
		
		final JSlider decaySlider = new JSlider(0,100);
		decaySlider.setValue(defaultDecay);
		decaySlider.setPaintLabels(true);
		decaySlider.addChangeListener(new ChangeListener() {
			@Override
			public void stateChanged(ChangeEvent arg0) {
				defaultDecay = decaySlider.getValue();
				if (delayEffect != null) {
					double decay = decaySlider.getValue() / 100.0;
					delayEffect.setDecay(decay);
				}
			}
		});
		
		
		
		JPanel params = new JPanel(new GridLayout(0,1));
		params.setBorder(new TitledBorder("2. Effect settings"));
		
		JLabel label = DemoStyle.readout("Decay", decaySlider, "%", 1);
		label.setToolTipText("The decay factor in % (100 is no change).");
		params.add(label);
		params.add(decaySlider);
		
		label = DemoStyle.readout("Echo length", echoLengthSlider, " ms", 1);
		label.setToolTipText("The echo length in ms.");
		params.add(label);
		params.add(echoLengthSlider);	
		
		final JSlider gainSlider = new JSlider(0,200);
		gainSlider.setValue(defaultInputGain);
		gainSlider.setPaintLabels(true);
		gainSlider.addChangeListener(new ChangeListener() {
			@Override
			public void stateChanged(ChangeEvent arg0) {
				defaultInputGain = gainSlider.getValue();
				if (inputGain != null) {
					double gainValue = gainSlider.getValue() / 100.0;
					inputGain.setGain(gainValue);
				}
			}
		});
		
		JPanel gainPanel = new JPanel(new BorderLayout());
		label = DemoStyle.readout("Gain", gainSlider, "%", 1);
		label.setToolTipText("Volume in % (100 is no change).");
		gainPanel.add(label,BorderLayout.NORTH);
		gainPanel.add(gainSlider,BorderLayout.CENTER);
		gainPanel.setBorder(new TitledBorder("3. Input gain"));
		
		add(inputPanel,BorderLayout.NORTH);
		add(params,BorderLayout.CENTER);
		add(gainPanel,BorderLayout.SOUTH);
	}
	


	public static void main(String... strings) throws InterruptedException,
			InvocationTargetException {
		DemoStyle.open(Delay::new, 490, 510);
	}

	public static class DelayStarter extends TarsosDSPExampleStarter {

		@Override
		public String name() {
			return "Echo effect";
		}

		@Override
		public String description(){
			return "Add a delayed echo to microphone audio.";
		}

		@Override
		public void start(String... args) {
			try {
				Delay.main(args);
			} catch (InterruptedException e) {
				throw new RuntimeException(e);
			} catch (InvocationTargetException e) {
				throw new RuntimeException(e);
			}
		}
	}
}
