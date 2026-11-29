long long solve(vector<int>& ropes) {
    vector<long long> v(ropes.begin(), ropes.end());
    long long total = 0;
    while (v.size() > 1) {
        int i1 = 0;
        for (int i = 1; i < (int)v.size(); i++) if (v[i] < v[i1]) i1 = i;
        long long a = v[i1]; v[i1] = v.back(); v.pop_back();
        int i2 = 0;
        for (int i = 1; i < (int)v.size(); i++) if (v[i] < v[i2]) i2 = i;
        long long b = v[i2]; v[i2] = v.back(); v.pop_back();
        total += a + b;
        v.push_back(a + b);
    }
    return total;
}
