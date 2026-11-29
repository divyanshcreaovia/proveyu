int solve(vector<int>& gas, vector<int>& cost) {
    int n = gas.size();
    for (int s = 0; s < n; s++) {
        long long tank = 0;
        int k = 0;
        for (; k < n; k++) {
            int i = (s + k) % n;
            tank += gas[i] - cost[i];
            if (tank < 0) break;
        }
        if (k == n) return s;
    }
    return -1;
}
