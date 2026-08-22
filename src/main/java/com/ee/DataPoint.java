package com.ee;

// Monad because I am slowly loosing my grip on reality
public class DataPoint{
    private double decimalValue;
    private int integerValue;
    private long longValue;
    private boolean isDecimal, isInteger, isLong;

    public DataPoint(double decimal){
        this.decimalValue = decimal;
        isDecimal = true;
        isInteger = false;
        isLong = false;
    }

    public DataPoint(int integer){
        this.integerValue = integer;
        isInteger = true;
        isLong = false;
        isDecimal = false;
    }

    public DataPoint(long longer){
        this.longValue = longer;
        isLong = true;
        isDecimal = false;
        isInteger = false;
    }

    @Override
    public String toString(){
        // filthy formatting but ehhh
        if(isDecimal)
            return Double.toString(decimalValue);
        else if (isInteger)
            return Integer.toString(integerValue);
        else
            return Long.toString(longValue);
    }
}
