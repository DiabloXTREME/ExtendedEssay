package com.ee;

// Monad because I am slowly loosing my grip on reality
public class DataPoint{
    private Number value1;
    private Number value2;

    public DataPoint(Number val1, Number val2){
        this.value1 = val1;
        this.value2 = val2;
    }

    public String xToString(){
        return value1.toString();
    }
    public String yToString(){
        return value2.toString();
    }
}
