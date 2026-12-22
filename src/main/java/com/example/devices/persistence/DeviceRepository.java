package com.example.devices.persistence;

import com.example.devices.domain.Device;
import com.example.devices.domain.DeviceState;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeviceRepository extends JpaRepository<Device, Long> {
    List<Device> findAllByOrderByIdAsc();
    List<Device> findByBrandOrderByIdAsc(String brand);
    List<Device> findByStateOrderByIdAsc(DeviceState state);
    List<Device> findByBrandAndStateOrderByIdAsc(String brand, DeviceState state);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Device d where d.id = :id")
    Optional<Device> findForUpdate(@Param("id") long id);
}
