vector<int> solve(vector<int>& nums) {
    long long a = LLONG_MIN, b = LLONG_MIN;
    int ca = 0, cb = 0;
    for (int x : nums) {
        if (x == a) ca++;
        else if (x == b) cb++;
        else if (ca == 0) { a = x; ca = 1; }
        else if (cb == 0) { b = x; cb = 1; }
        else { ca--; cb--; }
    }
    int fa = 0, fb = 0;
    for (int x : nums) { if (x == a) fa++; else if (x == b) fb++; }
    int bar = (int)nums.size() / 3;
    vector<int> res;
    if (fa > bar) res.push_back((int)a);
    if (fb > bar) res.push_back((int)b);
    sort(res.begin(), res.end());
    return res;
}
