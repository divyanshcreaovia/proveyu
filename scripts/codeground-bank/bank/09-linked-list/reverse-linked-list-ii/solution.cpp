ListNode* solve(ListNode* head, int left, int right) {
    vector<ListNode*> v;
    for (ListNode* p = head; p; p = p->next) v.push_back(p);
    reverse(v.begin() + (left - 1), v.begin() + right);
    for (size_t i = 0; i + 1 < v.size(); i++) v[i]->next = v[i + 1];
    v.back()->next = nullptr;
    return v[0];
}
