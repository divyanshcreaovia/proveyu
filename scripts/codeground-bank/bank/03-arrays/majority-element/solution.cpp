int solve(vector<int>& nums) {
    vector<int> a(nums);
    nth_element(a.begin(), a.begin() + a.size() / 2, a.end());
    return a[a.size() / 2];
}
