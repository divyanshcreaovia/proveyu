vector<int> solve(vector<int>& nums) {
    vector<int> a(nums), out;
    for (size_t i = 0; i < a.size(); i++) {
        int j = abs(a[i]) - 1;
        if (a[j] < 0) out.push_back(j + 1);
        else a[j] = -a[j];
    }
    sort(out.begin(), out.end());
    return out;
}
