int solve(vector<int>& stones) {
    vector<int> v = stones;
    while (v.size() > 1) {
        // find the two largest by scanning
        int i1 = 0;
        for (int i = 1; i < (int)v.size(); i++) if (v[i] > v[i1]) i1 = i;
        int a = v[i1]; v[i1] = v.back(); v.pop_back();
        int i2 = 0;
        for (int i = 1; i < (int)v.size(); i++) if (v[i] > v[i2]) i2 = i;
        int b = v[i2]; v[i2] = v.back(); v.pop_back();
        if (a != b) v.push_back(a - b);
    }
    return v.empty() ? 0 : v[0];
}
