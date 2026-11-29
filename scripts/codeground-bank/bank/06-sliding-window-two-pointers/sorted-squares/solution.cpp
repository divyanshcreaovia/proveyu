vector<int> solve(vector<int>& nums) {
    int n = nums.size();
    vector<int> out(n);
    int i = 0, j = n - 1;
    for (int pos = n - 1; pos >= 0; pos--) {
        int a = abs(nums[i]), b = abs(nums[j]);
        if (a > b) { out[pos] = a * a; i++; }
        else { out[pos] = b * b; j--; }
    }
    return out;
}
