vector<int> solve(vector<vector<int>>& ops) {
    int cap = ops[0][0];
    list<pair<int, int>> items;          // most recent first
    vector<int> out;
    for (size_t i = 1; i < ops.size(); i++) {
        int key = ops[i][1];
        auto it = items.begin();
        while (it != items.end() && it->first != key) ++it;
        if (ops[i][0] == 1) {
            if (it != items.end()) items.erase(it);
            else if ((int) items.size() == cap) items.pop_back();
            items.push_front({key, ops[i][2]});
        } else if (it != items.end()) {
            int v = it->second;
            items.erase(it);
            items.push_front({key, v});
            out.push_back(v);
        } else out.push_back(-1);
    }
    return out;
}
