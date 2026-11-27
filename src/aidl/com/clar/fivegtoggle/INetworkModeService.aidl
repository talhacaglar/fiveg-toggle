package com.clar.fivegtoggle;

interface INetworkModeService {
    void destroy() = 16777114;
    int detectActiveSlot() = 1;
    String getAllowedNetworkTypes(int slot) = 2;
    String setAllowedNetworkTypes(int slot, String bitmask) = 3;
    String getStatusInfo(int slot) = 4;
}
