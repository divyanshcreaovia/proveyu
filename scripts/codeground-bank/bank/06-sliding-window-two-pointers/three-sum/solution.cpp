vector<vector<int>> solve(vector<int>& nums) {
    vector<int> a(nums);
    sort(a.begin(), a.end());
    int n = a.size();
    vector<vector<int>> out;
    for (int i = 0; i < n - 2; i++) {
        if (i > 0 && a[i] == a[i - 1]) continue;
        if (a[i] > 0) break;
        int l = i + 1, r = n - 1;
        while (l < r) {
            int s = a[i] + a[l] + a[r];
            if (s < 0) l++;
            else if (s > 0) r--;
            else {
                out.push_back({a[i], a[l], a[r]});
                int lv = a[l], rv = a[r];
                while (l < r && a[l] == lv) l++;
                while (l < r && a[r] == rv) r--;
            }
        }
    }
    return out;
}
