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
import java.awt.Dimension;
import java.awt.Graphics;
import java.lang.reflect.InvocationTargetException;

import javax.swing.JFrame;
import javax.swing.JPanel;

import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.Oscilloscope;
import be.tarsos.dsp.Oscilloscope.OscilloscopeEventHandler;
import be.tarsos.dsp.example.TarsosDSPExampleStarter;

public class OscilloscopeExample extends JFrame implements OscilloscopeEventHandler {

	/**
	 * 
	 */
	private static final long serialVersionUID = 3501426880288136245L;
	int counter;
	double threshold;
	private final GaphPanel panel;
	
	public OscilloscopeExample() {
		this.setLayout(new BorderLayout());
		this.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		this.setTitle("Oscilloscope");
		JPanel inputPanel = new MicrophoneInputPanel(2048,
				dispatcher -> dispatcher.addAudioProcessor(new Oscilloscope(this)));
		panel = new GaphPanel();
		this.add(inputPanel,BorderLayout.NORTH);
		this.add(panel,BorderLayout.CENTER);
	}
	
	private static class GaphPanel extends JPanel{

		/**
		 * 
		 */
		private static final long serialVersionUID = 4969781241442094359L;
		
		float data[];
		
		public GaphPanel(){
			setMinimumSize(new Dimension(80,60)); 
		}
		
		public void paintComponent(Graphics g) {
	        super.paintComponent(g); //paint background
	        g.setColor(DemoStyle.INK);
			g.fillRect(0, 0,getWidth(), getHeight());
			g.setColor(DemoStyle.PAPER);
			if(data != null){
				float width = getWidth();
				float height = getHeight();
				float halfHeight = height / 2;
				for(int i=0; i < data.length ; i+=4){
					 g.drawLine((int)(data[i]* width),(int)( halfHeight - data[i+1]* height),(int)( data[i+2]*width),(int)( halfHeight - data[i+3]*height));
				}
			}
	    }
		
		public void paint(float[] data, AudioEvent event){
			this.data = data;
		}
	}
	
	

	public static void main(String... strings) throws InterruptedException,
			InvocationTargetException {
		DemoStyle.open(OscilloscopeExample::new, 640, 480);
	}

	@Override
	public void handleEvent(float[] data, AudioEvent event) {
		panel.paint(data,event);
		panel.repaint();
	}

	public static class HaarWaveletAudioCompressionStarter extends TarsosDSPExampleStarter {

		@Override
		public String name() {
			return "Oscilloscope";
		}

		@Override
		public String description(){
			return "Watch the waveform from your microphone.";
		}

		@Override
		public void start(String... args) {
			try {
				OscilloscopeExample.main(args);
			} catch (InvocationTargetException e) {
				throw new RuntimeException(e);
			} catch (InterruptedException e) {
				throw new RuntimeException(e);
			}
		}
	}
}
