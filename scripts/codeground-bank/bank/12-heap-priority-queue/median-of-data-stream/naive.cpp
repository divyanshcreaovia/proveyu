vector<int> solve(vector<int>& nums) {
    vector<int> a, out;
    for (int x : nums) {
        a.push_back(x);
        int n = a.size();
        nth_element(a.begin(), a.begin() + n / 2, a.end());
        int hi = a[n / 2];
        int lo = hi;
        if (n % 2 == 0) lo = *max_element(a.begin(), a.begin() + n / 2);
        out.push_back(lo + hi);
    }
    return out;
}
