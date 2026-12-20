package be.tarsos.dsp.ui.layers;

import javax.swing.Timer;
import be.tarsos.dsp.ui.LinkedPanel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.geom.Point2D;

import be.tarsos.dsp.ui.Axis;
import be.tarsos.dsp.ui.CoordinateSystem;

public class TooltipLayer implements ManagedLayer, MouseMotionListener,MouseListener{

	private final Timer timer;
	private boolean visible;
	private Point lastPoint;
	private Component component = null;
	private final CoordinateSystem cs;
	
	private final TooltipTextGenerator tooltipTextGenerator;
	
	public interface TooltipTextGenerator {
		public String generateTooltip(CoordinateSystem cs,Point2D point);
	}
	
	private final static TooltipTextGenerator defaultTooltipGenerator = new TooltipTextGenerator() {
		@Override
		public String generateTooltip(CoordinateSystem cs, Point2D point) {
			return String.format("[%.03f%s , %.02f%s]", point.getX()/1000.0,cs.getUnitsForAxis(Axis.X).getUnit(),point.getY(),cs.getUnitsForAxis(Axis.Y).getUnit());
		}
	};
	
	public TooltipLayer(CoordinateSystem cs){
		this(cs,defaultTooltipGenerator);
	}
	
	public TooltipLayer(CoordinateSystem cs,TooltipTextGenerator tooltipTextGenerator){
		this.cs = cs;
		this.tooltipTextGenerator = tooltipTextGenerator;
		
		timer = new Timer(1000, event -> {
			if (component != null) {
				visible = true;
				component.repaint();
			}
		});
		timer.setRepeats(false);
	}

	@Override public void attach(LinkedPanel panel) {}

	@Override public void detach() {
		timer.stop();
		if (visible) component.repaint();
		visible = false;
		component = null;
		lastPoint = null;
	}

	boolean pending() { return timer.isRunning(); }

	@Override
	public void draw(Graphics2D graphics) {
		if (visible) {
			Point2D unitPoint = LayerUtilities.pixelsToUnits(graphics, (int) lastPoint.getX(), (int) lastPoint.getY());
			
			int textYOffset = Math.round(LayerUtilities.pixelsToUnits(graphics,10, false));
			int textXOffset = Math.round(LayerUtilities.pixelsToUnits(graphics,10, true));
			
			String text = tooltipTextGenerator.generateTooltip(cs, unitPoint);
			
			LayerUtilities.drawString(graphics,text,unitPoint.getX() + textXOffset,unitPoint.getY()+textYOffset,false,true,Color.white,Color.black);
		}		
	}

	@Override
	public String getName() {
		return "Tooltip Layer";
	}

	@Override public void mouseDragged(MouseEvent e) { detach(); }
	@Override public void mouseClicked(MouseEvent e) {}
	@Override public void mousePressed(MouseEvent e) { detach(); }
	@Override public void mouseReleased(MouseEvent e) { mouseMoved(e); }
	@Override public void mouseEntered(MouseEvent e) { mouseMoved(e); }
	@Override public void mouseExited(MouseEvent e) { detach(); }

	@Override
	public void mouseMoved(MouseEvent e) {
		lastPoint = e.getPoint();
		component = e.getComponent();
		if (visible) component.repaint();
		visible = false;
		timer.restart();
	}
}
