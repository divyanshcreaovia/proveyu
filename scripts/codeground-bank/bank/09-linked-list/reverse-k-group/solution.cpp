ListNode* solve(ListNode* head, int k) {
    vector<ListNode*> v;
    for (ListNode* p = head; p; p = p->next) v.push_back(p);
    int n = v.size();
    for (int i = 0; i + k <= n; i += k) reverse(v.begin() + i, v.begin() + i + k);
    for (int i = 0; i + 1 < n; i++) v[i]->next = v[i + 1];
    v[n - 1]->next = nullptr;
    return v[0];
}
