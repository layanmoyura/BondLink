# Scoped Firewall Rules & Rollback (Stage 4a Echo Gateway)

> **Important:** Apply only the minimal UDP rule for the BondLink echo probe port (`51880/udp` by default). Do **not** add IP forwarding, masquerading, or broad NAT rules yet — full VPN forwarding belongs in Stage 3b after the Stage 3a security design review and encrypted session implementation.

## Option 1: `ufw` (Ubuntu/Debian)

Allow **only** UDP `51880` (do **not** remove SSH rule!):
```bash
sudo ufw allow 51880/udp comment 'BondLink echo probe gateway'
sudo ufw status numbered
```

### Rollback
```bash
sudo ufw delete allow 51880/udp
sudo ufw status numbered
```

## Option 2: `nftables` (rate-limited rule)

Add a scoped input rule (inspect existing ruleset first with `sudo nft list ruleset`):
```bash
sudo nft add rule inet filter input udp dport 51880 limit rate over 100/second burst 200 packets drop
sudo nft add rule inet filter input udp dport 51880 accept
```

### Rollback
List handles and delete only the two BondLink rules:
```bash
sudo nft -a list chain inet filter input
sudo nft delete rule inet filter input handle <HANDLE_1>
sudo nft delete rule inet filter input handle <HANDLE_2>
```

## Cloud Provider Security Group
In your cloud provider firewall/security group, allow **inbound UDP `51880`** only (and keep SSH restricted to your own IP where possible).
