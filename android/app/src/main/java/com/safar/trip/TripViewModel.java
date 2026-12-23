package com.safar.trip;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public class TripViewModel extends ViewModel {
    private final MutableLiveData<String> status = new MutableLiveData<>("Tracking is stopped.");
    public MutableLiveData<String> getStatus() { return status; }
    public void setStatus(String value) { status.setValue(value); }
}
