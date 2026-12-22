package com.rakvel.wms.settings;

import jakarta.persistence.*;

@Entity
@Table(name = "app_settings")
public class AppSettingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "setting_key", nullable = false, unique = true, length = 60)
    private String settingKey;

    @Column(name = "setting_value", nullable = false, length = 300)
    private String settingValue;

    public Long getId() { return id; }
    public String getSettingKey() { return settingKey; }
    public void setSettingKey(String settingKey) { this.settingKey = settingKey; }
    public String getSettingValue() { return settingValue; }
    public void setSettingValue(String settingValue) { this.settingValue = settingValue; }
}
