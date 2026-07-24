package com.ossremediator.ai;

public interface AIProvider {
    String getProviderName();
    boolean isAvailable();
    String complete(String prompt);
    
    class NoOpProvider implements AIProvider {
        @Override
        public String getProviderName() { return "NoOp"; }
        
        @Override
        public boolean isAvailable() { return true; }
        
        @Override
        public String complete(String prompt) { return "MEDIUM"; }
    }
}