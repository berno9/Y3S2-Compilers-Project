package pt.up.fe.comp2025.backend;

public class Limits {
    private int maxLocals;
    private int maxStack;
    private int currentStack;

    public Limits(){
        this.maxLocals = -1;
        this.maxStack =-1;
    }
    public void updateLocals(int regNumber){
        int actualNumber = regNumber+1;
        maxLocals = Math.max(maxLocals,actualNumber);
    }

    public int getMaxLocals(){
        if(maxLocals == -1){
            return 0;
        }
        return maxLocals;
    }
    public void increment(int value){
        currentStack += value;
        maxStack = Math.max(maxStack,currentStack);
    }
    public void decrement(int value){
        currentStack -= value;
    }

    public void increment(){
        increment(1);
    }
    public void decrement(){
        decrement(1);
    }
    public String getMaxStack(){
        if(maxStack == -1){
            return "0";
        }
        return Integer.toString(maxStack);
    }
}
