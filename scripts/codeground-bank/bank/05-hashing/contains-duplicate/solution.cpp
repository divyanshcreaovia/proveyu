bool solve(vector<int>& nums) {
    vector<int> a(nums);
    sort(a.begin(), a.end());
    for (size_t i = 1; i < a.size(); i++)
        if (a[i] == a[i - 1]) return true;
    return false;
}
