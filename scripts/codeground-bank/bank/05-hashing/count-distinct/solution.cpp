int solve(vector<int>& nums) {
    vector<int> a(nums);
    sort(a.begin(), a.end());
    return unique(a.begin(), a.end()) - a.begin();
}
