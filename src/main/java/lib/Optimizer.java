package lib;

public abstract class Optimizer {

	private int min = 0;
	private int max = 0;
	private Strategy strategy;

	public Optimizer(int min, int max,
			Strategy strategy) {
		super();
		this.min = min;
		this.max = max;
		this.strategy = strategy;
	}

	public abstract Strategy optimizeForProfit();

}
