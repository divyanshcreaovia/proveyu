int solve(vector<int>& nums) {
    for (int k = 1;; k++) {
        bool found = false;
        for (int x : nums) if (x == k) { found = true; break; }
        if (!found) return k;
    }
}
