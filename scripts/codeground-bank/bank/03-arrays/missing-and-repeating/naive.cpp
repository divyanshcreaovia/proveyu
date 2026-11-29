vector<int> solve(vector<int>& nums) {
    int n = nums.size(), rep = -1, miss = -1;
    for (int v = 1; v <= n; v++) {
        int c = 0;
        for (int x : nums) if (x == v) c++;
        if (c == 2) rep = v;
        if (c == 0) miss = v;
    }
    return {rep, miss};
}
