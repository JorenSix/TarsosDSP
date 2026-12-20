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

import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.border.TitledBorder;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import be.tarsos.dsp.GainProcessor;
import be.tarsos.dsp.effects.FlangerEffect;
import be.tarsos.dsp.example.TarsosDSPExampleStarter;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;
import be.tarsos.dsp.io.jvm.AudioDispatcherFactory;
import be.tarsos.dsp.io.jvm.AudioPlayer;
import be.tarsos.dsp.io.jvm.WaveformWriter;

public class Flanger extends JFrame {
	
	/**
	 * 
	 */
	private static final long serialVersionUID = -5020248948695915733L;
	private FlangerEffect flangerEffect;
	private GainProcessor inputGain;
	
	private int defaultInputGain = 100;//%
	private int defaultLength = 20;//ms
	private int defaultImpact = 50;//%
	private int defaultFrequency = 3;//Hz
	
	
	public Flanger() {
		this.setLayout(new BorderLayout());
		this.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

		this.setTitle("Flanger effect");
		
		JPanel inputPanel = buildInputPanel();		
		
		final JSlider flangerLengthSlider = new JSlider(1, 100);
		flangerLengthSlider.setValue(defaultLength);
		flangerLengthSlider.setPaintLabels(true);
		flangerLengthSlider.addChangeListener(new ChangeListener(){
			@Override
			public void stateChanged(ChangeEvent arg0) {
				if (flangerEffect != null) {
					double flangerLength = flangerLengthSlider.getValue() / 1000.0;
					flangerEffect.setFlangerLength(flangerLength);
				}
				defaultLength = flangerLengthSlider.getValue();
			}
		});
		
		final JSlider impact = new JSlider(0,100);
		impact.setValue(defaultImpact);
		impact.setPaintLabels(true);
		impact.addChangeListener(new ChangeListener() {
			@Override
			public void stateChanged(ChangeEvent arg0) {
				if (flangerEffect != null) {
					double depth = impact.getValue() / 100.0;
					flangerEffect.setWet(depth);
				}
				defaultImpact = impact.getValue();
			}
		});
		
		final JSlider lfoFrequency = new JSlider(0,100);
		lfoFrequency.setValue(defaultFrequency);
		lfoFrequency.setPaintLabels(true);
		lfoFrequency.addChangeListener(new ChangeListener() {
			@Override
			public void stateChanged(ChangeEvent arg0) {
				if (flangerEffect != null) {
					double frequency = lfoFrequency.getValue() / 10.0;
					flangerEffect.setLFOFrequency(frequency);		
				}
				defaultFrequency = lfoFrequency.getValue();		
			}
		});
		
		
		
		JPanel params = new JPanel(new GridLayout(0,1));
		params.setBorder(new TitledBorder("2. Effect settings"));
		
		JLabel label = DemoStyle.readout("Impact", impact, "%", 1);
		label.setToolTipText("The impact factor in % (100 is no change).");
		params.add(label);
		params.add(impact);
		
		label = DemoStyle.readout("Flanger length", flangerLengthSlider, " ms", 1);
		label.setToolTipText("The flanger buffer length in ms.");
		params.add(label);
		params.add(flangerLengthSlider);	
		
		label = DemoStyle.readout("LFO frequency", lfoFrequency, " Hz", 10);
		label.setToolTipText("Modulation frequency in Hz.");
		params.add(label);
		params.add(lfoFrequency);
		
		final JSlider gainSlider = new JSlider(0,200);
		gainSlider.setValue(defaultInputGain);
		gainSlider.setPaintLabels(true);
		gainSlider.addChangeListener(new ChangeListener() {
			@Override
			public void stateChanged(ChangeEvent arg0) {
				if (inputGain != null) {
					double gainValue = gainSlider.getValue() / 100.0;
					inputGain.setGain(gainValue);
				}
				defaultInputGain = gainSlider.getValue();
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
	


	private JPanel buildInputPanel() {
		MicrophoneInputPanel input = new MicrophoneInputPanel(1024, dispatcher -> {
			TarsosDSPAudioFormat format = dispatcher.getFormat();
			flangerEffect = new FlangerEffect(defaultLength / 1000.0, defaultImpact / 100.0,
					format.getSampleRate(), defaultFrequency / 10.0);
			inputGain = new GainProcessor(defaultInputGain / 100.0);
			dispatcher.addAudioProcessor(inputGain);
			dispatcher.addAudioProcessor(flangerEffect);
			dispatcher.addAudioProcessor(new WaveformWriter(format, "flanger.wav"));
			dispatcher.addAudioProcessor(new AudioPlayer(format));
		});
		JButton chooseFileButton = DemoStyle.button("Choose file…");
		chooseFileButton.addActionListener(event -> {
			JFileChooser chooser = new JFileChooser();
			if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
				String path = chooser.getSelectedFile().getAbsolutePath();
				input.open(() -> AudioDispatcherFactory.fromPipe(path, 44100, 1024, 0), "Playing file");
			}
		});
		JPanel panel = new JPanel(new BorderLayout());
		panel.add(input, BorderLayout.NORTH);
		panel.add(chooseFileButton, BorderLayout.SOUTH);
		return panel;
	}

	public static void main(String... strings) throws InterruptedException,
			InvocationTargetException {
		DemoStyle.open(Flanger::new, 520, 630);
	}

	public static class FlangerStarter extends TarsosDSPExampleStarter {

		@Override
		public String name() {
			return "Flanger effect";
		}

		@Override
		public String description(){
			return "Sweep a short delay over a file or live input.";
		}

		@Override
		public void start(String... args) {
			try {
				Flanger.main(args);
			} catch (InterruptedException e) {
				throw new RuntimeException(e);
			} catch (InvocationTargetException e) {
				throw new RuntimeException(e);
			}
		}
	}
}
