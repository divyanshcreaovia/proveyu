bool solve(vector<int>& nums) {
    int n = nums.size();
    for (int s = 0; s < n; s++) {  // try every rotation
        bool ok = true;
        for (int i = 1; i < n && ok; i++)
            if (nums[(s + i - 1) % n] > nums[(s + i) % n]) ok = false;
        if (ok) return true;
    }
    return false;
}
